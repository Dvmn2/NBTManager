package net.dvmn2.nbtmanager.client.gui.tab;

import net.dvmn2.nbtmanager.client.gui.EditorScreen;
import net.dvmn2.nbtmanager.client.network.ItemData;
import net.dvmn2.nbtmanager.client.network.ItemPayload;
import net.dvmn2.nbtmanager.client.network.Tab;
import net.dvmn2.nbtmanager.client.state.NBTManagerState;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Edits the custom name and the lore. The lore is one multi-line text box: every line of the box is one lore
 * line. Client thread only.
 *
 * <p>An empty box means "no lore", so a lore of exactly one blank line cannot be typed; an item that already
 * has such a lore keeps it as long as the box is not changed.
 */
public final class LoreTab extends EditorTab {

    private static final String ERROR_LINES = "nbtmanager.error.lore_lines";
    private static final String ERROR_LINE_LENGTH = "nbtmanager.error.lore_line_length";
    private static final String LINE_SEPARATOR = "\n";
    private static final int MIN_BOX_HEIGHT = 36;

    private final ItemData.Lore original;
    private final String originalText;
    private String customName;
    private String text;

    public LoreTab(EditorScreen screen, ItemPayload source, NBTManagerState.Hello hello) {
        super(screen, source, hello);
        original = source.data().lore();
        customName = original.customName() == null ? "" : original.customName();
        originalText = String.join(LINE_SEPARATOR, original.lines());
        text = originalText;
    }

    @Override
    public Tab tab() {
        return Tab.LORE;
    }

    @Override
    protected List<Row> rows() {
        List<Row> rows = new ArrayList<>();
        rows.add(textRow(Text.translatable("nbtmanager.lore.custom_name"), customName, hello.maxTextLength(), null, 0,
                value -> customName = value, true));
        rows.add(new Row(CAPTION_HEIGHT, rowTop ->
                label(left(), rowTop, Text.translatable("nbtmanager.lore.lines"))));
        // Three rows, each followed by a gap; the box takes everything the other two rows leave.
        int used = CONTROL_HEIGHT + CAPTION_HEIGHT + 3 * ROW_GAP;
        int boxHeight = Math.max(MIN_BOX_HEIGHT, contentHeight() - used);
        rows.add(new Row(boxHeight, rowTop -> editBox(left(), rowTop, contentWidth(), boxHeight, text, maxTotalLength(),
                value -> {
                    text = value;
                    screen.onChanged(true);
                })));
        return rows;
    }

    @Override
    public ItemData merge(ItemData base) {
        List<String> lines = text.equals(originalText) ? original.lines() : parseLines();
        return base.withLore(new ItemData.Lore(blankToNull(customName), lines));
    }

    @Override
    public @Nullable String validate() {
        if (text.equals(originalText)) {
            return null;
        }
        List<String> lines = parseLines();
        if (lines.size() > hello.maxLoreLines()) {
            return ERROR_LINES;
        }
        for (String line : lines) {
            if (line.length() > hello.maxTextLength()) {
                return ERROR_LINE_LENGTH;
            }
        }
        return null;
    }

    /** Splits the box into lines; an empty box has no lines, trailing blank lines are kept. */
    private List<String> parseLines() {
        String normalized = text.replace("\r", "");
        if (normalized.isEmpty()) {
            return List.of();
        }
        return List.of(normalized.split(LINE_SEPARATOR, -1));
    }

    /** Character limit of the whole box: every allowed line at full length plus the separators. */
    private int maxTotalLength() {
        return hello.maxLoreLines() * (hello.maxTextLength() + LINE_SEPARATOR.length());
    }
}
