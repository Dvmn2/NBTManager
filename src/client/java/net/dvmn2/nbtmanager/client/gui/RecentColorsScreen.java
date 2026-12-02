package net.dvmn2.nbtmanager.client.gui;

import net.dvmn2.nbtmanager.client.NBTManagerConfig;
import net.dvmn2.nbtmanager.client.preset.RecentColorStore;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;

/**
 * The settings of the recent color buttons: one row per slot with its color, a hex field and a pin switch. A pinned
 * slot keeps its color and does not take new recent colors; an empty hex field empties the slot. OK stores the
 * rows and returns to the parent; Esc or Cancel returns without a change. Client thread only.
 */
public final class RecentColorsScreen extends Screen {

    private static final int PANEL_WIDTH = 220;
    private static final int MARGIN = 8;
    private static final int TITLE_HEIGHT = 14;
    private static final int HINT_HEIGHT = 14;
    private static final int CONTROL_HEIGHT = 20;
    private static final int ROW_GAP = 4;
    private static final int SWATCH_SIZE = 20;
    private static final int PIN_WIDTH = 84;
    private static final int HEX_LENGTH = 6;
    private static final int COLOR_TEXT = 0xFFFFFFFF;
    private static final int COLOR_INFO = 0xFFAAAAAA;
    private static final int COLOR_SWATCH_BACKGROUND = 0xFF202020;
    private static final int COLOR_OPAQUE = 0xFF000000;
    private static final int COLOR_FIELD = 0xFFE0E0E0;
    private static final int COLOR_FIELD_INVALID = 0xFFFF5555;

    private final Screen parent;
    private final int[] colors = RecentColorStore.colors();
    private final boolean[] pinned = RecentColorStore.pinned();
    private final ButtonWidget[] pinButtons = new ButtonWidget[NBTManagerConfig.RECENT_SLOTS];
    private int panelLeft;
    private int rowsTop;

    /**
     * Creates the screen with the stored slots as the draft.
     *
     * @param parent the screen to return to
     */
    public RecentColorsScreen(Screen parent) {
        super(Text.translatable("nbtmanager.recent.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int rows = NBTManagerConfig.RECENT_SLOTS;
        int panelHeight = TITLE_HEIGHT + HINT_HEIGHT + rows * (CONTROL_HEIGHT + ROW_GAP) + CONTROL_HEIGHT;
        panelLeft = (width - PANEL_WIDTH) / 2;
        int panelTop = Math.max(MARGIN, (height - panelHeight) / 2);
        rowsTop = panelTop + TITLE_HEIGHT + HINT_HEIGHT;
        int hexLeft = panelLeft + SWATCH_SIZE + ROW_GAP;
        int hexWidth = PANEL_WIDTH - SWATCH_SIZE - PIN_WIDTH - 2 * ROW_GAP;

        for (int i = 0; i < rows; i++) {
            int slot = i;
            int rowTop = rowsTop + i * (CONTROL_HEIGHT + ROW_GAP);
            TextFieldWidget hexField = new TextFieldWidget(textRenderer, hexLeft, rowTop, hexWidth, CONTROL_HEIGHT,
                    Text.translatable("nbtmanager.color.hex"));
            hexField.setMaxLength(HEX_LENGTH);
            hexField.setTextPredicate(text -> text.chars().allMatch(c -> Character.digit(c, 16) >= 0));
            hexField.setText(colors[slot] == NBTManagerConfig.NO_COLOR ? "" : ColorSelector.hex(colors[slot]));
            hexField.setChangedListener(text -> onHexChanged(slot, text, hexField));
            addDrawableChild(hexField);

            pinButtons[slot] = addDrawableChild(ButtonWidget.builder(pinText(slot), pressed -> {
                pinned[slot] = !pinned[slot];
                pressed.setMessage(pinText(slot));
            }).dimensions(hexLeft + hexWidth + ROW_GAP, rowTop, PIN_WIDTH, CONTROL_HEIGHT).build());
            pinButtons[slot].active = colors[slot] != NBTManagerConfig.NO_COLOR;
        }

        int footerTop = rowsTop + rows * (CONTROL_HEIGHT + ROW_GAP);
        int buttonWidth = (PANEL_WIDTH - ROW_GAP) / 2;
        addDrawableChild(ButtonWidget.builder(Text.translatable("nbtmanager.button.ok"), pressed -> {
            RecentColorStore.replace(colors, pinned);
            close();
        }).dimensions(panelLeft, footerTop, buttonWidth, CONTROL_HEIGHT).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("nbtmanager.button.cancel"), pressed -> close())
                .dimensions(panelLeft + buttonWidth + ROW_GAP, footerTop, PANEL_WIDTH - buttonWidth - ROW_GAP,
                        CONTROL_HEIGHT)
                .build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        int panelTop = rowsTop - TITLE_HEIGHT - HINT_HEIGHT;
        context.drawTextWithShadow(textRenderer, title, panelLeft, panelTop, COLOR_TEXT);
        context.drawTextWithShadow(textRenderer, Text.translatable("nbtmanager.recent.hint"), panelLeft,
                panelTop + TITLE_HEIGHT, COLOR_INFO);
        for (int i = 0; i < colors.length; i++) {
            int rowTop = rowsTop + i * (CONTROL_HEIGHT + ROW_GAP);
            int fill = colors[i] == NBTManagerConfig.NO_COLOR ? COLOR_SWATCH_BACKGROUND : COLOR_OPAQUE | colors[i];
            context.fill(panelLeft, rowTop, panelLeft + SWATCH_SIZE, rowTop + SWATCH_SIZE, fill);
        }
    }

    @Override
    public void close() {
        if (client != null) {
            client.setScreen(parent);
        }
    }

    private Text pinText(int slot) {
        return Text.translatable(pinned[slot] ? "nbtmanager.recent.pinned" : "nbtmanager.recent.unpinned");
    }

    /** An empty field empties the slot, a full hex color sets it, anything else is marked and ignored. */
    private void onHexChanged(int slot, String text, TextFieldWidget field) {
        @Nullable Integer parsed = text.isEmpty() ? Integer.valueOf(NBTManagerConfig.NO_COLOR)
                : ColorSelector.parseHex(text);
        field.setEditableColor(parsed == null ? COLOR_FIELD_INVALID : COLOR_FIELD);
        if (parsed == null) {
            return;
        }
        colors[slot] = parsed;
        boolean hasColor = parsed != NBTManagerConfig.NO_COLOR;
        if (!hasColor) {
            pinned[slot] = false;
            pinButtons[slot].setMessage(pinText(slot));
        }
        pinButtons[slot].active = hasColor;
    }
}
