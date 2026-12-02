package net.dvmn2.nbtmanager.client.gui;

import net.dvmn2.nbtmanager.client.NBTManagerConfig;
import net.dvmn2.nbtmanager.client.preset.RecentColorStore;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Style;
import net.minecraft.text.Text;

import java.util.function.Consumer;

/**
 * A gradient picker shown over the editor: two color choices side by side, each with a saturation/value square, a
 * hue slider, a hex field and the recent color buttons, and between them a bar that shows the gradient. OK reports
 * the two colors as a {@code <gradient>} tag pair, remembers both as recent colors and returns to the editor; Esc or
 * Cancel returns without a change. A button under OK and Cancel opens the settings of the recent color buttons.
 * Client thread only.
 */
public final class GradientScreen extends Screen {

    /**
     * A chosen gradient.
     *
     * @param from the color at the start as {@code 0xRRGGBB}
     * @param to   the color at the end as {@code 0xRRGGBB}
     */
    public record Result(int from, int to) {

        /** Returns the tag that starts the gradient. */
        public String openTag() {
            return "<gradient:#" + ColorSelector.hex(from) + ":#" + ColorSelector.hex(to) + ">";
        }

        /** Returns the tag that ends the gradient. */
        public String closeTag() {
            return "</gradient>";
        }
    }

    private static final int PANEL_WIDTH = 270;
    private static final int PANEL_HEIGHT = 240;
    private static final int MARGIN = 8;
    private static final int TITLE_HEIGHT = 14;
    private static final int SIDE_SIZE = 104;
    private static final int BAR_INSET = 6;
    private static final int CONTROL_HEIGHT = 20;
    private static final int ROW_GAP = 4;
    private static final int RECENT_BUTTON = 18;
    private static final int RECENT_GAP = 3;
    private static final int RGB_CHANNELS = 3;
    private static final int CHANNEL_BITS = 8;
    private static final int CHANNEL_MAX = 255;
    private static final int COLOR_TEXT = 0xFFFFFFFF;
    private static final int COLOR_BORDER = 0xFF000000;
    private static final int COLOR_OPAQUE = 0xFF000000;
    private static final int COLOR_EMPTY_SLOT = 0xFF404040;
    private static final int DEFAULT_FROM = 0xFF0000;
    private static final int DEFAULT_TO = 0x0000FF;
    private static final String RECENT_MARK = "\u2B1B";

    private final Screen parent;
    private final Consumer<Result> onPick;
    private final ColorSelector from = new ColorSelector(DEFAULT_FROM);
    private final ColorSelector to = new ColorSelector(DEFAULT_TO);
    private int panelLeft;
    private int bodyTop;

    /**
     * Creates the picker.
     *
     * @param parent the screen to return to
     * @param onPick called with the chosen gradient before returning to {@code parent}
     */
    public GradientScreen(Screen parent, Consumer<Result> onPick) {
        super(Text.translatable("nbtmanager.gradient.title"));
        this.parent = parent;
        this.onPick = onPick;
    }

    @Override
    protected void init() {
        panelLeft = (width - PANEL_WIDTH) / 2;
        int panelTop = Math.max(MARGIN, (height - PANEL_HEIGHT) / 2);
        bodyTop = panelTop + TITLE_HEIGHT;
        int step = CONTROL_HEIGHT + ROW_GAP;
        int toLeft = panelLeft + PANEL_WIDTH - SIDE_SIZE;

        TextFieldWidget fromHex = addSide(from, panelLeft);
        addSide(to, toLeft);

        int recentTop = bodyTop + SIDE_SIZE + 2 * step + ROW_GAP;
        addRecentButtons(from, panelLeft, recentTop);
        addRecentButtons(to, toLeft, recentTop);

        int footerTop = recentTop + RECENT_BUTTON + ROW_GAP + ROW_GAP;
        int buttonWidth = (PANEL_WIDTH - ROW_GAP) / 2;
        addDrawableChild(ButtonWidget.builder(Text.translatable("nbtmanager.button.ok"), pressed -> {
            RecentColorStore.remember(from.rgb());
            RecentColorStore.remember(to.rgb());
            onPick.accept(new Result(from.rgb(), to.rgb()));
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
        setInitialFocus(fromHex);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawTextWithShadow(textRenderer, title, panelLeft, bodyTop - TITLE_HEIGHT, COLOR_TEXT);
        int barLeft = panelLeft + SIDE_SIZE + BAR_INSET;
        int barWidth = PANEL_WIDTH - 2 * (SIDE_SIZE + BAR_INSET);
        context.fill(barLeft - 1, bodyTop - 1, barLeft + barWidth + 1, bodyTop + SIDE_SIZE + 1, COLOR_BORDER);
        for (int column = 0; column < barWidth; column++) {
            int color = COLOR_OPAQUE | blend(from.rgb(), to.rgb(), column / (float) (barWidth - 1));
            context.fill(barLeft + column, bodyTop, barLeft + column + 1, bodyTop + SIDE_SIZE, color);
        }
    }

    @Override
    public void close() {
        if (client != null) {
            client.setScreen(parent);
        }
    }

    /** Adds the square, the hue slider and the hex field of one color choice; returns its hex field. */
    private TextFieldWidget addSide(ColorSelector selector, int left) {
        int step = CONTROL_HEIGHT + ROW_GAP;
        addDrawableChild(selector.createSquare(left, bodyTop, SIDE_SIZE));
        addDrawableChild(selector.createHueSlider(left, bodyTop + SIDE_SIZE + ROW_GAP, SIDE_SIZE, CONTROL_HEIGHT));
        return addDrawableChild(
                selector.createHexField(textRenderer, left, bodyTop + SIDE_SIZE + ROW_GAP + step, SIDE_SIZE,
                        CONTROL_HEIGHT));
    }

    /** Adds one button per recent color slot; a button sets the color of {@code selector}. */
    private void addRecentButtons(ColorSelector selector, int left, int top) {
        int[] recent = RecentColorStore.colors();
        for (int i = 0; i < recent.length; i++) {
            int slotColor = recent[i];
            boolean empty = slotColor == NBTManagerConfig.NO_COLOR;
            Text mark = Text.literal(RECENT_MARK)
                    .setStyle(Style.EMPTY.withColor(empty ? COLOR_EMPTY_SLOT : slotColor));
            ButtonWidget button = ButtonWidget.builder(mark, pressed -> selector.setRgb(slotColor))
                    .dimensions(left + i * (RECENT_BUTTON + RECENT_GAP), top, RECENT_BUTTON, RECENT_BUTTON)
                    .build();
            button.active = !empty;
            addDrawableChild(button);
        }
    }

    /** The color a fraction of the way from {@code start} to {@code end}, channel by channel. */
    private static int blend(int start, int end, float fraction) {
        int result = 0;
        for (int channel = 0; channel < RGB_CHANNELS; channel++) {
            int shift = channel * CHANNEL_BITS;
            int a = (start >> shift) & CHANNEL_MAX;
            int b = (end >> shift) & CHANNEL_MAX;
            result |= Math.round(a + (b - a) * fraction) << shift;
        }
        return result;
    }
}
