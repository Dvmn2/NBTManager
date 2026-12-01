package net.dvmn2.nbtmanager.client.gui;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;

/**
 * A color picker shown over the editor: a saturation/value square, a hue slider, a hex field and, for the shadow
 * color, an alpha slider. OK reports the chosen color as a MiniMessage tag pair and returns to the editor; Esc or
 * Cancel returns without a change. Client thread only.
 */
public final class ColorPickerScreen extends Screen {

    /**
     * A chosen color.
     *
     * @param rgb    the color as {@code 0xRRGGBB}
     * @param alpha  the opacity 0 to 255; used only for a shadow color
     * @param shadow true if the color is for the text shadow instead of the text
     */
    public record Result(int rgb, int alpha, boolean shadow) {

        /** Returns the tag that starts the color. */
        public String openTag() {
            if (shadow) {
                return "<shadow:#" + hex() + String.format(Locale.ROOT, "%02x", alpha) + ">";
            }
            return "<#" + hex() + ">";
        }

        /** Returns the tag that ends the color. */
        public String closeTag() {
            return shadow ? "</shadow>" : "</#" + hex() + ">";
        }

        private String hex() {
            return String.format(Locale.ROOT, "%06x", rgb);
        }
    }

    private static final int PANEL_WIDTH = 270;
    private static final int PANEL_HEIGHT = 178;
    private static final int MARGIN = 8;
    private static final int TITLE_HEIGHT = 14;
    private static final int SQUARE_SIZE = 120;
    private static final int CONTROL_HEIGHT = 20;
    private static final int ROW_GAP = 4;
    private static final int SWATCH_HEIGHT = 22;
    private static final int HEX_LENGTH = 6;
    private static final int ALPHA_MAX = 255;
    private static final int HUE_DEGREES = 360;
    private static final int COLOR_TEXT = 0xFFFFFFFF;
    private static final int COLOR_INFO = 0xFFAAAAAA;
    private static final int COLOR_FIELD = 0xFFE0E0E0;
    private static final int COLOR_FIELD_INVALID = 0xFFFF5555;
    private static final int COLOR_SWATCH_BACKGROUND = 0xFF202020;
    private static final int COLOR_OPAQUE = 0xFF000000;
    private static final int RGB_MASK = 0xFFFFFF;

    private final Screen parent;
    private final Consumer<Result> onPick;
    private int rgb = RGB_MASK;
    private float hue;
    private float saturation;
    private float value = 1f;
    private int alpha = ALPHA_MAX;
    private boolean shadow;
    private boolean syncing;
    private ColorSquareWidget square;
    private ValueSlider hueSlider;
    private ValueSlider alphaSlider;
    private TextFieldWidget hexField;
    private int swatchLeft;
    private int swatchTop;
    private int swatchWidth;

    /**
     * Creates the picker.
     *
     * @param parent the screen to return to
     * @param onPick called with the chosen color before returning to {@code parent}
     */
    public ColorPickerScreen(Screen parent, Consumer<Result> onPick) {
        super(Text.translatable("nbtmanager.color.title"));
        this.parent = parent;
        this.onPick = onPick;
    }

    @Override
    protected void init() {
        int panelLeft = (width - PANEL_WIDTH) / 2;
        int panelTop = Math.max(MARGIN, (height - PANEL_HEIGHT) / 2);
        int bodyTop = panelTop + TITLE_HEIGHT;
        int columnLeft = panelLeft + SQUARE_SIZE + MARGIN;
        int columnWidth = PANEL_WIDTH - SQUARE_SIZE - MARGIN;
        int step = CONTROL_HEIGHT + ROW_GAP;

        square = addDrawableChild(new ColorSquareWidget(panelLeft, bodyTop, SQUARE_SIZE, this::onSquarePicked));
        square.set(hue, saturation, value);

        addDrawableChild(ButtonWidget.builder(modeText(), pressed -> {
            shadow = !shadow;
            pressed.setMessage(modeText());
            alphaSlider.active = shadow;
        }).dimensions(columnLeft, bodyTop, columnWidth, CONTROL_HEIGHT).build());

        hueSlider = addDrawableChild(new ValueSlider(columnLeft, bodyTop + step, columnWidth, CONTROL_HEIGHT, hue,
                fraction -> Text.translatable("nbtmanager.color.hue", Math.round(fraction * HUE_DEGREES)),
                this::onHueChanged));
        alphaSlider = addDrawableChild(new ValueSlider(columnLeft, bodyTop + 2 * step, columnWidth, CONTROL_HEIGHT,
                alpha / (double) ALPHA_MAX,
                fraction -> Text.translatable("nbtmanager.color.alpha", Math.round(fraction * ALPHA_MAX)),
                fraction -> alpha = (int) Math.round(fraction * ALPHA_MAX)));
        alphaSlider.active = shadow;

        hexField = new TextFieldWidget(textRenderer, columnLeft, bodyTop + 3 * step, columnWidth, CONTROL_HEIGHT,
                Text.translatable("nbtmanager.color.hex"));
        hexField.setMaxLength(HEX_LENGTH);
        hexField.setTextPredicate(text -> text.chars().allMatch(c -> Character.digit(c, 16) >= 0));
        hexField.setText(String.format(Locale.ROOT, "%06x", rgb));
        hexField.setChangedListener(this::onHexChanged);
        addDrawableChild(hexField);

        swatchLeft = columnLeft;
        swatchTop = bodyTop + 4 * step;
        swatchWidth = columnWidth;

        int footerTop = bodyTop + SQUARE_SIZE + MARGIN;
        int buttonWidth = (PANEL_WIDTH - ROW_GAP) / 2;
        addDrawableChild(ButtonWidget.builder(Text.translatable("nbtmanager.button.ok"), pressed -> {
            onPick.accept(new Result(rgb, alpha, shadow));
            close();
        }).dimensions(panelLeft, footerTop, buttonWidth, CONTROL_HEIGHT).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("nbtmanager.button.cancel"), pressed -> close())
                .dimensions(panelLeft + buttonWidth + ROW_GAP, footerTop, PANEL_WIDTH - buttonWidth - ROW_GAP,
                        CONTROL_HEIGHT)
                .build());
        setInitialFocus(hexField);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        int panelLeft = (width - PANEL_WIDTH) / 2;
        int panelTop = Math.max(MARGIN, (height - PANEL_HEIGHT) / 2);
        context.drawTextWithShadow(textRenderer, title, panelLeft, panelTop, COLOR_TEXT);

        int shown = shadow ? (alpha << 24) | rgb : COLOR_OPAQUE | rgb;
        context.fill(swatchLeft, swatchTop, swatchLeft + swatchWidth, swatchTop + SWATCH_HEIGHT,
                COLOR_SWATCH_BACKGROUND);
        context.fill(swatchLeft, swatchTop, swatchLeft + swatchWidth, swatchTop + SWATCH_HEIGHT, shown);
        context.drawTextWithShadow(textRenderer, Text.literal(new Result(rgb, alpha, shadow).openTag()), swatchLeft,
                swatchTop + SWATCH_HEIGHT + ROW_GAP, COLOR_INFO);
    }

    @Override
    public void close() {
        if (client != null) {
            client.setScreen(parent);
        }
    }

    private Text modeText() {
        return Text.translatable(shadow ? "nbtmanager.color.mode.shadow" : "nbtmanager.color.mode.text");
    }

    private void onSquarePicked(float pickedSaturation, float pickedValue) {
        saturation = pickedSaturation;
        value = pickedValue;
        updateRgbFromHsv();
    }

    private void onHueChanged(double fraction) {
        hue = (float) fraction;
        square.set(hue, saturation, value);
        updateRgbFromHsv();
    }

    private void updateRgbFromHsv() {
        rgb = Hsv.toRgb(hue, saturation, value);
        syncing = true;
        hexField.setText(String.format(Locale.ROOT, "%06x", rgb));
        syncing = false;
    }

    private void onHexChanged(String text) {
        if (syncing) {
            return;
        }
        @Nullable Integer parsed = parseHex(text);
        hexField.setEditableColor(parsed == null ? COLOR_FIELD_INVALID : COLOR_FIELD);
        if (parsed == null) {
            return;
        }
        rgb = parsed;
        Hsv hsv = Hsv.ofRgb(rgb, hue);
        hue = hsv.hue();
        saturation = hsv.saturation();
        value = hsv.value();
        square.set(hue, saturation, value);
        hueSlider.set(hue);
    }

    private static @Nullable Integer parseHex(String text) {
        if (text.length() != HEX_LENGTH) {
            return null;
        }
        int parsed = 0;
        for (int i = 0; i < text.length(); i++) {
            int digit = Character.digit(text.charAt(i), 16);
            if (digit < 0) {
                return null;
            }
            parsed = (parsed << 4) | digit;
        }
        return parsed;
    }

    /** A horizontal slider over 0 to 1 whose label is computed from the value. */
    private static final class ValueSlider extends SliderWidget {

        private final DoubleFunction<Text> labeler;
        private final DoubleConsumer onValue;

        ValueSlider(int x, int y, int width, int height, double initial, DoubleFunction<Text> labeler,
                DoubleConsumer onValue) {
            super(x, y, width, height, Text.empty(), initial);
            this.labeler = labeler;
            this.onValue = onValue;
            updateMessage();
        }

        /** Moves the handle without notifying the listener. */
        void set(double fraction) {
            value = Math.max(0.0, Math.min(1.0, fraction));
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(labeler.apply(value));
        }

        @Override
        protected void applyValue() {
            onValue.accept(value);
        }
    }
}
