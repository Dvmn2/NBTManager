package net.dvmn2.nbtmanager.client.gui;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

import java.util.Map;
import java.util.function.IntConsumer;

/**
 * Shows the player's inventory as a grid so that the player can choose one item, for example as the remainder of
 * a food. Slots that are not offered (empty, or the item being edited) are drawn dark and cannot be chosen.
 * Picking a slot reports its number and returns to the parent; Esc or Cancel returns without a choice.
 * Client thread only.
 */
public final class SlotPickerScreen extends Screen {

    private static final int COLUMNS = 9;
    private static final int CELL = 18;
    private static final int MAIN_FIRST = 9;
    private static final int MAIN_LAST = 35;
    private static final int HOTBAR_LAST = 8;
    private static final int HEAD = 39;
    private static final int OFF_HAND = 40;
    private static final int HOTBAR_ROW = 3;
    private static final int EXTRA_ROW = 4;
    private static final int HOTBAR_GAP = 4;
    private static final int EXTRA_GAP = 8;
    private static final int OFF_HAND_COLUMN = 8;
    private static final int TITLE_TOP = 12;
    private static final int GRID_TOP = 34;
    private static final int INFO_OFFSET = 8;
    private static final int FOOTER_BUTTON_OFFSET = 24;
    private static final int CANCEL_BUTTON_WIDTH = 80;
    private static final int BUTTON_HEIGHT = 20;
    private static final int COLOR_TEXT = 0xFFFFFFFF;
    private static final int COLOR_INFO = 0xFFAAAAAA;
    private static final int COLOR_CELL = 0xFF373737;
    private static final int COLOR_CELL_UNAVAILABLE = 0xFF1A1A1A;
    private static final int COLOR_HOVER = 0x80FFFFFF;

    private final Screen parent;
    private final Map<Integer, Long> selectable;
    private final IntConsumer onPick;
    private int gridLeft;

    /**
     * Creates the picker.
     *
     * @param parent     the screen to return to
     * @param selectable the slots that may be chosen, keyed by inventory slot
     * @param onPick     called with the chosen slot before returning to {@code parent}
     */
    public SlotPickerScreen(Screen parent, Map<Integer, Long> selectable, IntConsumer onPick) {
        super(Text.translatable("nbtmanager.slot_picker.title"));
        this.parent = parent;
        this.selectable = selectable;
        this.onPick = onPick;
    }

    @Override
    protected void init() {
        gridLeft = (width - COLUMNS * CELL) / 2;
        addDrawableChild(ButtonWidget.builder(Text.translatable("nbtmanager.button.cancel"), pressed -> close())
                .dimensions((width - CANCEL_BUTTON_WIDTH) / 2, height - FOOTER_BUTTON_OFFSET, CANCEL_BUTTON_WIDTH,
                        BUTTON_HEIGHT)
                .build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawTextWithShadow(textRenderer, title, gridLeft, TITLE_TOP, COLOR_TEXT);
        int hovered = slotAt(mouseX, mouseY);
        for (int slot = 0; slot <= OFF_HAND; slot++) {
            renderSlot(context, slot, slot == hovered);
        }
        renderInfo(context, hovered);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (super.mouseClicked(click, doubled)) {
            return true;
        }
        int slot = slotAt(click.x(), click.y());
        if (slot < 0 || !selectable.containsKey(slot)) {
            return false;
        }
        onPick.accept(slot);
        close();
        return true;
    }

    @Override
    public void close() {
        if (client != null) {
            client.setScreen(parent);
        }
    }

    // ---------- Internals ----------

    private void renderSlot(DrawContext context, int slot, boolean hovered) {
        int left = cellLeft(slot);
        int top = cellTop(slot);
        boolean available = selectable.containsKey(slot);
        context.fill(left, top, left + CELL, top + CELL, available ? COLOR_CELL : COLOR_CELL_UNAVAILABLE);
        ItemStack stack = stackAt(slot);
        if (!stack.isEmpty()) {
            context.drawItem(stack, left + 1, top + 1);
            context.drawStackOverlay(textRenderer, stack, left + 1, top + 1);
        }
        if (hovered && available) {
            context.fill(left, top, left + CELL, top + CELL, COLOR_HOVER);
        }
    }

    /** Names the hovered item under the grid; an item that cannot be chosen is marked as such. */
    private void renderInfo(DrawContext context, int hovered) {
        if (hovered < 0) {
            return;
        }
        ItemStack stack = stackAt(hovered);
        if (stack.isEmpty()) {
            return;
        }
        Text name = Text.empty().append(stack.getName()).append(Text.literal(" x" + stack.getCount()));
        int infoTop = cellTop(OFF_HAND) + CELL + INFO_OFFSET;
        context.drawTextWithShadow(textRenderer, name, gridLeft, infoTop, COLOR_TEXT);
        if (!selectable.containsKey(hovered)) {
            context.drawTextWithShadow(textRenderer, Text.translatable("nbtmanager.slot_picker.unavailable"),
                    gridLeft, infoTop + textRenderer.fontHeight + 2, COLOR_INFO);
        }
    }

    private ItemStack stackAt(int slot) {
        if (client == null || client.player == null) {
            return ItemStack.EMPTY;
        }
        PlayerInventory inventory = client.player.getInventory();
        return slot < inventory.size() ? inventory.getStack(slot) : ItemStack.EMPTY;
    }

    /** Returns the slot under the point, or -1. */
    private int slotAt(double x, double y) {
        for (int slot = 0; slot <= OFF_HAND; slot++) {
            int left = cellLeft(slot);
            int top = cellTop(slot);
            if (x >= left && x < left + CELL && y >= top && y < top + CELL) {
                return slot;
            }
        }
        return -1;
    }

    private int cellLeft(int slot) {
        return gridLeft + column(slot) * CELL;
    }

    private int cellTop(int slot) {
        int row = row(slot);
        int top = GRID_TOP + row * CELL;
        if (row >= HOTBAR_ROW) {
            top += HOTBAR_GAP;
        }
        if (row >= EXTRA_ROW) {
            top += EXTRA_GAP;
        }
        return top;
    }

    private static int column(int slot) {
        if (slot >= MAIN_FIRST && slot <= MAIN_LAST) {
            return (slot - MAIN_FIRST) % COLUMNS;
        }
        if (slot <= HOTBAR_LAST) {
            return slot;
        }
        // Armor runs from the head (left) to the feet; the off hand sits at the right end.
        return slot == OFF_HAND ? OFF_HAND_COLUMN : HEAD - slot;
    }

    private static int row(int slot) {
        if (slot >= MAIN_FIRST && slot <= MAIN_LAST) {
            return (slot - MAIN_FIRST) / COLUMNS;
        }
        return slot <= HOTBAR_LAST ? HOTBAR_ROW : EXTRA_ROW;
    }
}
