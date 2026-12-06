package net.dvmn2.nbtmanager.client.gui;

import net.dvmn2.nbtmanager.client.preset.RecentColorStore;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.Locale;
import java.util.function.Consumer;

/**
 * A color picker shown over the editor: a saturation/value square, a hue slider drawn over the hue map, a hex
 * field and, for the shadow color, an alpha slider. OK reports the chosen color as a MiniMessage tag pair, remembers
 * a text color as a recent color and returns to the editor; Esc or Cancel returns without a change. A button under
 * OK and Cancel opens the settings of the recent color buttons. Client thread only.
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
            return ColorSelector.hex(rgb);
        }
    }

    private static final int PANEL_WIDTH = 270;
    private static final int PANEL_HEIGHT = 190;
    private static final int MARGIN = 8;
    private static final int TITLE_HEIGHT = 14;
    private static final int SQUARE_SIZE = 120;
    private static final int CONTROL_HEIGHT = 20;
    private static final int ROW_GAP = 4;
    private static final int SWATCH_SIZE = 22;
    private static final int SWATCH_TEXT_GAP = 4;
    private static final int ALPHA_MAX = 255;
    private static final int COLOR_TEXT = 0xFFFFFFFF;
    private static final int COLOR_INFO = 0xFFAAAAAA;
    private static final int COLOR_SWATCH_BACKGROUND = 0xFF202020;
    private static final int COLOR_OPAQUE = 0xFF000000;

    private final Screen parent;
    private final Consumer<Result> onPick;
    private final ColorSelector selector = new ColorSelector(0xFFFFFF);
    private int alpha = ALPHA_MAX;
    private boolean shadow;
    private ValueSlider alphaSlider;
    private int swatchLeft;
    private int swatchTop;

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

        addDrawableChild(selector.createSquare(panelLeft, bodyTop, SQUARE_SIZE));
        TextFieldWidget hexField = addControlColumn(panelLeft + SQUARE_SIZE + MARGIN, bodyTop,
                PANEL_WIDTH - SQUARE_SIZE - MARGIN);
        addFooter(panelLeft, bodyTop + SQUARE_SIZE + MARGIN);
        setInitialFocus(hexField);
    }

    /** Adds the mode button, the sliders and the hex field right of the square; returns the hex field. */
    private TextFieldWidget addControlColumn(int columnLeft, int bodyTop, int columnWidth) {
        int step = CONTROL_HEIGHT + ROW_GAP;
        addDrawableChild(ButtonWidget.builder(modeText(), pressed -> {
            shadow = !shadow;
            pressed.setMessage(modeText());
            alphaSlider.active = shadow;
        }).dimensions(columnLeft, bodyTop, columnWidth, CONTROL_HEIGHT).build());

        addDrawableChild(selector.createHueSlider(columnLeft, bodyTop + step, columnWidth, CONTROL_HEIGHT));
        alphaSlider = addDrawableChild(new ValueSlider(columnLeft, bodyTop + 2 * step, columnWidth, CONTROL_HEIGHT,
                alpha / (double) ALPHA_MAX,
                fraction -> Text.translatable("nbtmanager.color.alpha", Math.round(fraction * ALPHA_MAX)),
                fraction -> alpha = (int) Math.round(fraction * ALPHA_MAX)));
        alphaSlider.active = shadow;

        TextFieldWidget hexField = addDrawableChild(
                selector.createHexField(textRenderer, columnLeft, bodyTop + 3 * step, columnWidth, CONTROL_HEIGHT));
        swatchLeft = columnLeft;
        swatchTop = bodyTop + 4 * step;
        return hexField;
    }

    private void addFooter(int panelLeft, int footerTop) {
        int step = CONTROL_HEIGHT + ROW_GAP;
        int buttonWidth = (PANEL_WIDTH - ROW_GAP) / 2;
        addDrawableChild(ButtonWidget.builder(Text.translatable("nbtmanager.button.ok"), pressed -> {
            if (!shadow) {
                RecentColorStore.remember(selector.rgb());
            }
            onPick.accept(new Result(selector.rgb(), alpha, shadow));
            close();
        }).dimensions(panelLeft, footerTop, buttonWidth, CONTROL_HEIGHT).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("nbtmanager.button.cancel"), pressed -> close())
                .dimensions(panelLeft + buttonWidth + ROW_GAP, footerTop, PANEL_WIDTH - buttonWidth - ROW_GAP,
                        CONTROL_HEIGHT)
                .build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("nbtmanager.color.recent_settings"),
                        pressed -> client.setScreen(new RecentColorsScreen(this)))
                .dimensions(panelLeft, footerTop + step, PANEL_WIDTH, CONTROL_HEIGHT)
                .build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        int panelLeft = (width - PANEL_WIDTH) / 2;
        int panelTop = Math.max(MARGIN, (height - PANEL_HEIGHT) / 2);
        context.drawTextWithShadow(textRenderer, title, panelLeft, panelTop, COLOR_TEXT);

        int rgb = selector.rgb();
        int shown = shadow ? (alpha << 24) | rgb : COLOR_OPAQUE | rgb;
        context.fill(swatchLeft, swatchTop, swatchLeft + SWATCH_SIZE, swatchTop + SWATCH_SIZE,
                COLOR_SWATCH_BACKGROUND);
        context.fill(swatchLeft, swatchTop, swatchLeft + SWATCH_SIZE, swatchTop + SWATCH_SIZE, shown);
        context.drawTextWithShadow(textRenderer, Text.literal(new Result(rgb, alpha, shadow).openTag()),
                swatchLeft + SWATCH_SIZE + SWATCH_TEXT_GAP, swatchTop + (SWATCH_SIZE - textRenderer.fontHeight) / 2,
                COLOR_INFO);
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
}
