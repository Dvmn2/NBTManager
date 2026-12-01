package net.dvmn2.nbtmanager.client.gui.tab;

import net.dvmn2.nbtmanager.client.gui.ColorPickerScreen;
import net.dvmn2.nbtmanager.client.gui.EditorScreen;
import net.dvmn2.nbtmanager.client.gui.MarkupFlag;
import net.dvmn2.nbtmanager.client.gui.PickerScreen;
import net.dvmn2.nbtmanager.client.gui.PresetMenuScreen;
import net.dvmn2.nbtmanager.client.gui.SelectionAccess;
import net.dvmn2.nbtmanager.client.gui.SymbolsScreen;
import net.dvmn2.nbtmanager.client.network.ItemData;
import net.dvmn2.nbtmanager.client.network.ItemPayload;
import net.dvmn2.nbtmanager.client.network.Tab;
import net.dvmn2.nbtmanager.client.state.NBTManagerState;
import net.minecraft.client.gui.widget.EditBoxWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Edits the custom name and the lore. The lore is one multi-line text box: every line of the box is one lore
 * line. Client thread only.
 *
 * <p>An empty box means "no lore", so a lore of exactly one blank line cannot be typed; an item that already
 * has such a lore keeps it as long as the box is not changed.
 *
 * <p>Four buttons insert markup into the field that was edited last: flags and colors go to the cursor or around
 * the selection, a symbol replaces the selection, presets save or replace the selection. The pickers are separate
 * screens, so the selection is captured when a button is pressed and the cursor is restored when the tab is rebuilt.
 */
public final class LoreTab extends EditorTab {

    private static final String ERROR_LINES = "nbtmanager.error.lore_lines";
    private static final String ERROR_LINE_LENGTH = "nbtmanager.error.lore_line_length";
    private static final String LINE_SEPARATOR = "\n";
    private static final int MIN_BOX_HEIGHT = 36;
    private static final int BUTTON_COUNT = 4;

    /** The text field the markup buttons act on. */
    private enum Target { NAME, LORE }

    private final ItemData.Lore original;
    private final String originalText;
    private String customName;
    private String text;
    private @Nullable TextFieldWidget nameField;
    private @Nullable EditBoxWidget loreBox;
    private Target target = Target.LORE;
    private int selectionStart;
    private int selectionEnd;
    private @Nullable Target restoreTarget;
    private int restoreCursor;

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
        nameField = null;
        loreBox = null;
        List<Row> rows = new ArrayList<>();
        rows.add(new Row(CONTROL_HEIGHT, this::buildNameRow));
        rows.add(new Row(CONTROL_HEIGHT, this::buildButtonRow));
        rows.add(new Row(CAPTION_HEIGHT, rowTop ->
                label(left(), rowTop, Text.translatable("nbtmanager.lore.lines"))));
        // Four rows, each followed by a gap; the box takes everything the other three rows leave.
        int used = 2 * CONTROL_HEIGHT + CAPTION_HEIGHT + 4 * ROW_GAP;
        int boxHeight = Math.max(MIN_BOX_HEIGHT, contentHeight() - used);
        rows.add(new Row(boxHeight, rowTop -> buildLoreBox(rowTop, boxHeight)));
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

    private void buildNameRow(int rowTop) {
        label(left(), rowTop, Text.translatable("nbtmanager.lore.custom_name"));
        TextFieldWidget field = textField(left() + LABEL_WIDTH, rowTop, contentWidth() - LABEL_WIDTH, customName,
                hello.maxTextLength(), value -> {
                    customName = value;
                    target = Target.NAME;
                    screen.onChanged(true);
                });
        nameField = field;
        if (restoreTarget == Target.NAME) {
            SelectionAccess.place(field, restoreCursor);
            screen.setFocused(field);
            restoreTarget = null;
        }
    }

    private void buildButtonRow(int rowTop) {
        int buttonWidth = (contentWidth() - (BUTTON_COUNT - 1) * GAP) / BUTTON_COUNT;
        int lastWidth = contentWidth() - (BUTTON_COUNT - 1) * (buttonWidth + GAP);
        String[] keys = {"flags", "colors", "symbols", "presets"};
        Runnable[] actions = {this::openFlags, this::openColors, this::openSymbols, this::openPresets};
        for (int i = 0; i < BUTTON_COUNT; i++) {
            int width = i == BUTTON_COUNT - 1 ? lastWidth : buttonWidth;
            button(left() + i * (buttonWidth + GAP), rowTop, width,
                    Text.translatable("nbtmanager.lore." + keys[i]), actions[i]);
        }
    }

    private void buildLoreBox(int rowTop, int boxHeight) {
        EditBoxWidget box = editBox(left(), rowTop, contentWidth(), boxHeight, text, maxTotalLength(), value -> {
            text = value;
            target = Target.LORE;
            screen.onChanged(true);
        });
        loreBox = box;
        if (restoreTarget == Target.LORE) {
            SelectionAccess.place(box, restoreCursor);
            screen.setFocused(box);
            restoreTarget = null;
        }
    }

    private void openFlags() {
        captureSelection();
        List<PickerScreen.Entry<MarkupFlag>> entries = Arrays.stream(MarkupFlag.values())
                .map(MarkupFlag::toEntry)
                .toList();
        screen.open(parent -> new PickerScreen<>(parent, Text.translatable("nbtmanager.picker.flag"), entries,
                flag -> wrap(flag.open(), flag.close()), null));
    }

    private void openColors() {
        captureSelection();
        screen.open(parent -> new ColorPickerScreen(parent, color -> wrap(color.openTag(), color.closeTag())));
    }

    private void openSymbols() {
        captureSelection();
        screen.open(parent -> new SymbolsScreen(parent, symbol -> replaceRange(selectionStart, selectionEnd, symbol)));
    }

    private void openPresets() {
        captureSelection();
        String current = currentText();
        String toSave = selectionStart < selectionEnd ? current.substring(selectionStart, selectionEnd) : current;
        screen.open(parent -> new PresetMenuScreen(parent, toSave,
                preset -> replaceRange(selectionStart, selectionEnd, preset.text())));
    }

    /**
     * Remembers which field the buttons act on and what is selected in it. The field that has focus when a button
     * is pressed wins; otherwise the one edited last is used, and a field that is not on this page counts as
     * having its cursor at the end.
     */
    private void captureSelection() {
        if (nameField != null && nameField.isFocused()) {
            target = Target.NAME;
        } else if (loreBox != null && loreBox.isFocused()) {
            target = Target.LORE;
        }
        String current = currentText();
        SelectionAccess.Range range = new SelectionAccess.Range(current.length(), current.length());
        if (target == Target.NAME && nameField != null) {
            range = SelectionAccess.of(nameField);
        } else if (target == Target.LORE && loreBox != null) {
            range = SelectionAccess.of(loreBox);
        }
        selectionStart = Math.min(range.start(), current.length());
        selectionEnd = Math.min(range.end(), current.length());
    }

    private String currentText() {
        return target == Target.NAME ? customName : text;
    }

    /**
     * Inserts a tag at the captured cursor, or wraps the captured selection in a tag pair. A tag without a closing
     * tag goes after the selection instead.
     */
    private void wrap(String open, @Nullable String close) {
        if (close == null) {
            replaceRange(selectionEnd, selectionEnd, open);
        } else if (selectionStart < selectionEnd) {
            String selected = currentText().substring(selectionStart, selectionEnd);
            replaceRange(selectionStart, selectionEnd, open + selected + close);
        } else {
            replaceRange(selectionStart, selectionStart, open);
        }
    }

    /** Replaces a range of the captured field and asks for the cursor to be placed after the new text. */
    private void replaceRange(int start, int end, String replacement) {
        String inserted = target == Target.NAME ? replacement.replace(LINE_SEPARATOR, " ") : replacement;
        String current = currentText();
        int safeStart = Math.min(start, current.length());
        int safeEnd = Math.min(Math.max(end, safeStart), current.length());
        String result = current.substring(0, safeStart) + inserted + current.substring(safeEnd);
        if (target == Target.NAME) {
            customName = result;
        } else {
            text = result;
        }
        restoreTarget = target;
        restoreCursor = safeStart + inserted.length();
        screen.onChanged(true);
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
