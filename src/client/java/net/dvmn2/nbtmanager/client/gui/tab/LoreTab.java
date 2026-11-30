package net.dvmn2.nbtmanager.client.gui.tab;

import net.dvmn2.nbtmanager.client.gui.EditorScreen;
import net.dvmn2.nbtmanager.client.network.ItemData;
import net.dvmn2.nbtmanager.client.network.ItemPayload;
import net.dvmn2.nbtmanager.client.network.Tab;
import net.dvmn2.nbtmanager.client.state.NBTManagerState;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Edits the lore lines. */
public final class LoreTab extends EditorTab {

    private static final int BUTTONS_PER_ROW = 3;
    private static final int ADD_BUTTON_WIDTH = 120;

    private final List<String> lines;

    public LoreTab(EditorScreen screen, ItemPayload source, NBTManagerState.Hello hello) {
        super(screen, source, hello);
        lines = new ArrayList<>(source.data().lore());
    }

    @Override
    public Tab tab() {
        return Tab.LORE;
    }

    @Override
    protected List<Row> rows() {
        List<Row> rows = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            rows.add(lineRow(i));
        }
        rows.add(new Row(CONTROL_HEIGHT, rowTop -> {
            ButtonWidget add = button(left(), rowTop, ADD_BUTTON_WIDTH, Text.translatable("nbtmanager.button.add_line"),
                    () -> {
                        lines.add("");
                        rebuildAtEnd();
                        screen.onChanged(true);
                    });
            add.active = lines.size() < hello.maxLoreLines();
        }));
        return rows;
    }

    @Override
    public ItemData merge(ItemData base) {
        return base.withLore(List.copyOf(lines));
    }

    private Row lineRow(int index) {
        return new Row(CONTROL_HEIGHT, rowTop -> {
            int fieldWidth = contentWidth() - BUTTONS_PER_ROW * (SMALL_BUTTON + GAP);
            textField(left(), rowTop, fieldWidth, lines.get(index), hello.maxTextLength(), value -> {
                lines.set(index, value);
                screen.onChanged(true);
            });
            int buttonLeft = left() + fieldWidth + GAP;
            button(buttonLeft, rowTop, SMALL_BUTTON, Text.literal("\u2191"), () -> move(index, -1));
            button(buttonLeft + SMALL_BUTTON + GAP, rowTop, SMALL_BUTTON, Text.literal("\u2193"),
                    () -> move(index, 1));
            button(buttonLeft + 2 * (SMALL_BUTTON + GAP), rowTop, SMALL_BUTTON, Text.literal("X"), () -> {
                lines.remove(index);
                rebuild();
                screen.onChanged(true);
            });
        });
    }

    private void move(int index, int delta) {
        int target = index + delta;
        if (target < 0 || target >= lines.size()) {
            return;
        }
        Collections.swap(lines, index, target);
        rebuild();
        screen.onChanged(true);
    }
}
