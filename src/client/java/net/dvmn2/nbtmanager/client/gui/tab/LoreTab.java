package net.dvmn2.nbtmanager.client.gui.tab;

import net.dvmn2.nbtmanager.client.NBTManagerConfig;
import net.dvmn2.nbtmanager.client.gui.ColorPickerScreen;
import net.dvmn2.nbtmanager.client.gui.EditorScreen;
import net.dvmn2.nbtmanager.client.gui.GradientScreen;
import net.dvmn2.nbtmanager.client.gui.MarkupEditor;
import net.dvmn2.nbtmanager.client.gui.MarkupFlag;
import net.dvmn2.nbtmanager.client.gui.PickerScreen;
import net.dvmn2.nbtmanager.client.gui.PresetMenuScreen;
import net.dvmn2.nbtmanager.client.gui.RichTextBox;
import net.dvmn2.nbtmanager.client.gui.SelectionAccess;
import net.dvmn2.nbtmanager.client.gui.SymbolsScreen;
import net.dvmn2.nbtmanager.client.network.ItemData;
import net.dvmn2.nbtmanager.client.network.ItemPayload;
import net.dvmn2.nbtmanager.client.network.Tab;
import net.dvmn2.nbtmanager.client.preset.RecentColorStore;
import net.dvmn2.nbtmanager.client.state.NBTManagerState;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.EditBoxWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;

/**
 * Edits the custom name and the lore. The lore is one multi-line text box: every line of the box is one lore
 * line. Client thread only.
 *
 * <p>An empty box means "no lore", so a lore of exactly one blank line cannot be typed; an item that already
 * has such a lore keeps it as long as the box is not changed.
 *
 * <p>Two views show the same text, and the editor's view switch (right of Cancel) flips between them. The
 * formatted view, the default, hides the tags and draws their effect ({@link RichTextBox}); the flags view shows
 * the MiniMessage source in plain text boxes. The draft is always the source, so nothing is lost by switching.
 *
 * <p>Right of the lore caption are seven square quick buttons for bold, italic, underlined, strikethrough,
 * obfuscated, gradient and reset, then one square button per recent color. They act at once on the field edited
 * last; the gradient button opens {@link GradientScreen}.
 *
 * <p>Every change of the custom name or the lore, typed or made by a button, is a step of one history for the whole
 * tab. Ctrl+Z undoes a step, Ctrl+Shift+Z and Ctrl+Y redo it, whichever widget has focus. Characters typed or
 * deleted one after another join into one step until a pause or another kind of edit breaks the series. The
 * history lives as long as the editor.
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
    private static final int CAPTION_GAP = 6;
    private static final int GROUP_GAP = 6;
    private static final String RECENT_MARK = "\u2B1B";
    private static final int COLOR_EMPTY_SLOT = 0x404040;
    /** Most steps the history keeps. */
    private static final int MAX_HISTORY = 200;
    /** Longest pause between two typed characters that still belong to one step, milliseconds. */
    private static final long JOIN_WINDOW_MS = 1000L;
    /** Most characters a single typed or deleted character adds to the source (an escaped bracket is two). */
    private static final int MAX_TYPED_DELTA = 2;

    /** A quick format button: the tag it inserts and how its letter looks. */
    private enum QuickFormat {
        BOLD(MarkupFlag.BOLD, "B", Formatting.BOLD),
        ITALIC(MarkupFlag.ITALIC, "I", Formatting.ITALIC),
        UNDERLINED(MarkupFlag.UNDERLINED, "U", Formatting.UNDERLINE),
        STRIKETHROUGH(MarkupFlag.STRIKETHROUGH, "S", Formatting.STRIKETHROUGH),
        OBFUSCATED(MarkupFlag.OBFUSCATED, "O", Formatting.OBFUSCATED),
        /** A single letter cannot show a gradient, so it gets a color between the default gradient ends. */
        GRADIENT(MarkupFlag.GRADIENT, "G", Formatting.LIGHT_PURPLE),
        /** The reset button has no symbol. */
        RESET(MarkupFlag.RESET, "", null);

        private final MarkupFlag flag;
        private final String glyph;
        private final @Nullable Formatting formatting;

        QuickFormat(MarkupFlag flag, String glyph, @Nullable Formatting formatting) {
            this.flag = flag;
            this.glyph = glyph;
            this.formatting = formatting;
        }

        Text glyphText() {
            MutableText text = Text.literal(glyph);
            return formatting == null ? text : text.formatted(formatting);
        }
    }

    /** The text field the markup buttons act on. */
    private enum Target { NAME, LORE }

    /** How an edit changed the text; only typing and deleting join into one history step. */
    private enum EditKind { INSERT, DELETE, OTHER }

    /** The custom name and the lore as they were before a step. */
    private record Snapshot(String name, String text) {
    }

    private final ItemData.Lore original;
    private final String originalText;
    private final Deque<Snapshot> undoSteps = new ArrayDeque<>();
    private final Deque<Snapshot> redoSteps = new ArrayDeque<>();
    private String customName;
    private String text;
    private @Nullable ClickableWidget nameWidget;
    private @Nullable ClickableWidget loreWidget;
    private boolean formatted = true;
    private Target target = Target.LORE;
    private int selectionStart;
    private int selectionEnd;
    private @Nullable Target restoreTarget;
    private int restoreCursor;
    private EditKind lastKind = EditKind.OTHER;
    private @Nullable Target lastEdited;
    private long lastEditMs;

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
        nameWidget = null;
        loreWidget = null;
        List<Row> rows = new ArrayList<>();
        rows.add(new Row(CONTROL_HEIGHT, this::buildNameRow));
        rows.add(new Row(CONTROL_HEIGHT, this::buildButtonRow));
        rows.add(new Row(CONTROL_HEIGHT, this::buildCaptionRow));
        // Four rows, each followed by a gap; the box takes everything the other three rows leave.
        int used = 3 * CONTROL_HEIGHT + 4 * ROW_GAP;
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

    @Override
    public Text viewSwitchLabel() {
        return Text.translatable(formatted ? "nbtmanager.view.formatted" : "nbtmanager.view.flags");
    }

    @Override
    public void switchView() {
        captureSelection();
        formatted = !formatted;
        restoreTarget = target;
        restoreCursor = selectionEnd;
        rebuild();
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int modifiers = input.modifiers();
        if ((modifiers & (GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SUPER)) == 0) {
            return false;
        }
        boolean shift = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;
        switch (input.key()) {
            case GLFW.GLFW_KEY_Z -> {
                if (shift) {
                    step(redoSteps, undoSteps);
                } else {
                    step(undoSteps, redoSteps);
                }
            }
            case GLFW.GLFW_KEY_Y -> step(redoSteps, undoSteps);
            default -> {
                return false;
            }
        }
        return true;
    }

    private void buildNameRow(int rowTop) {
        label(left(), rowTop, Text.translatable("nbtmanager.lore.custom_name"));
        int fieldLeft = left() + LABEL_WIDTH;
        int fieldWidth = contentWidth() - LABEL_WIDTH;
        Consumer<String> onChange = value -> {
            record(Target.NAME, value, true);
            customName = value;
            target = Target.NAME;
            screen.onChanged(true);
        };
        ClickableWidget field = formatted
                ? screen.addContent(new RichTextBox(screen.font(), fieldLeft, rowTop, fieldWidth, CONTROL_HEIGHT,
                        false, hello.maxTextLength(), customName, onChange))
                : textField(fieldLeft, rowTop, fieldWidth, customName, hello.maxTextLength(), onChange);
        nameWidget = field;
        restoreFocus(Target.NAME, field);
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

    // ---------- Quick buttons ----------

    /** The lore caption with the quick format buttons and the recent color buttons to its right. */
    private void buildCaptionRow(int rowTop) {
        Text caption = Text.translatable("nbtmanager.lore.lines");
        label(left(), rowTop, caption);
        int x = left() + screen.font().getWidth(caption) + CAPTION_GAP;
        for (QuickFormat format : QuickFormat.values()) {
            MarkupFlag flag = format.flag;
            Runnable action = format == QuickFormat.GRADIENT ? this::openGradient
                    : () -> applyFlagNow(flag);
            addQuickButton(x, rowTop, format.glyphText(), flag.label(), action);
            x += SMALL_BUTTON + GAP;
        }
        x += GROUP_GAP - GAP;
        for (int color : RecentColorStore.colors()) {
            boolean empty = color == NBTManagerConfig.NO_COLOR;
            Text mark = Text.literal(RECENT_MARK)
                    .setStyle(Style.EMPTY.withColor(empty ? COLOR_EMPTY_SLOT : color));
            ColorPickerScreen.Result result = new ColorPickerScreen.Result(color, 0, false);
            ButtonWidget button = addQuickButton(x, rowTop, mark,
                    empty ? null : Text.literal(result.openTag()), () -> applyNow(result.openTag(), result.closeTag()));
            button.active = !empty;
            x += SMALL_BUTTON + GAP;
        }
    }

    private ButtonWidget addQuickButton(int x, int rowTop, Text glyph, @Nullable Text tooltip, Runnable action) {
        ButtonWidget button = button(x, rowTop, SMALL_BUTTON, glyph, action);
        if (tooltip != null) {
            button.setTooltip(Tooltip.of(tooltip));
        }
        return button;
    }

    /** Applies a flag to the field edited last at once and shows the result. */
    private void applyFlagNow(MarkupFlag flag) {
        captureSelection();
        applyFlag(flag);
        rebuild();
    }

    /** Inserts markup into the field edited last at once and shows the result. */
    private void applyNow(String open, @Nullable String close) {
        captureSelection();
        wrap(open, close);
        rebuild();
    }

    private void openGradient() {
        captureSelection();
        screen.open(parent -> new GradientScreen(parent, gradient -> wrap(gradient.openTag(), gradient.closeTag())));
    }

    // ---------- Fields and menus ----------

    private void buildLoreBox(int rowTop, int boxHeight) {
        Consumer<String> onChange = value -> {
            record(Target.LORE, value, true);
            text = value;
            target = Target.LORE;
            screen.onChanged(true);
        };
        ClickableWidget box = formatted
                ? screen.addContent(new RichTextBox(screen.font(), left(), rowTop, contentWidth(), boxHeight, true,
                        maxTotalLength(), text, onChange))
                : editBox(left(), rowTop, contentWidth(), boxHeight, text, maxTotalLength(), onChange);
        loreWidget = box;
        restoreFocus(Target.LORE, box);
    }

    /** Puts the cursor back into a rebuilt field when it is the one the player was editing. */
    private void restoreFocus(Target which, ClickableWidget widget) {
        if (restoreTarget != which) {
            return;
        }
        if (widget instanceof RichTextBox box) {
            SelectionAccess.place(box, restoreCursor);
        } else if (widget instanceof TextFieldWidget field) {
            SelectionAccess.place(field, restoreCursor);
        } else if (widget instanceof EditBoxWidget box) {
            SelectionAccess.place(box, restoreCursor);
        }
        screen.setFocused(widget);
        restoreTarget = null;
    }

    private void openFlags() {
        captureSelection();
        List<PickerScreen.Entry<MarkupFlag>> entries = Arrays.stream(MarkupFlag.values())
                .map(MarkupFlag::toEntry)
                .toList();
        screen.open(parent -> new PickerScreen<>(parent, Text.translatable("nbtmanager.picker.flag"), entries,
                this::applyFlag, null));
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
        if (nameWidget != null && nameWidget.isFocused()) {
            target = Target.NAME;
        } else if (loreWidget != null && loreWidget.isFocused()) {
            target = Target.LORE;
        }
        String current = currentText();
        SelectionAccess.Range range = new SelectionAccess.Range(current.length(), current.length());
        ClickableWidget widget = target == Target.NAME ? nameWidget : loreWidget;
        if (widget instanceof RichTextBox box) {
            range = SelectionAccess.of(box);
        } else if (widget instanceof TextFieldWidget field) {
            range = SelectionAccess.of(field);
        } else if (widget instanceof EditBoxWidget box) {
            range = SelectionAccess.of(box);
        }
        selectionStart = Math.min(range.start(), current.length());
        selectionEnd = Math.min(range.end(), current.length());
    }

    private String currentText() {
        return target == Target.NAME ? customName : text;
    }

    /**
     * Applies a flag to the captured selection: a decoration the whole selection has is taken off it, a reset
     * affects only the selection, and any other flag is inserted as a tag or a tag pair by {@link #wrap}.
     */
    private void applyFlag(MarkupFlag flag) {
        MarkupEditor.Edit edit = MarkupEditor.apply(flag, currentText(), selectionStart, selectionEnd,
                target == Target.LORE);
        if (edit == null) {
            wrap(flag.open(), flag.close());
            return;
        }
        replaceWhole(edit.source(), edit.cursor());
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
        replaceWhole(result, safeStart + inserted.length());
    }

    /** Sets the text of the captured field and asks for the cursor to be placed at {@code cursor}. */
    private void replaceWhole(String result, int cursor) {
        record(target, result, false);
        if (target == Target.NAME) {
            customName = result;
        } else {
            text = result;
        }
        restoreTarget = target;
        restoreCursor = cursor;
        screen.onChanged(true);
    }

    // ---------- History ----------

    /** Saves the state before a change of a field as a history step, unless the change joins the last one. */
    private void record(Target which, String next, boolean typed) {
        String previous = which == Target.NAME ? customName : text;
        if (next.equals(previous)) {
            return;
        }
        EditKind kind = typed ? kindOf(next.length() - previous.length()) : EditKind.OTHER;
        long now = Util.getMeasuringTimeMs();
        boolean joins = kind != EditKind.OTHER && kind == lastKind && which == lastEdited
                && now - lastEditMs <= JOIN_WINDOW_MS && !undoSteps.isEmpty();
        if (!joins) {
            push(undoSteps, new Snapshot(customName, text));
        }
        redoSteps.clear();
        lastKind = kind;
        lastEdited = which;
        lastEditMs = now;
    }

    private static EditKind kindOf(int delta) {
        if (delta >= 1 && delta <= MAX_TYPED_DELTA) {
            return EditKind.INSERT;
        }
        return delta <= -1 && delta >= -MAX_TYPED_DELTA ? EditKind.DELETE : EditKind.OTHER;
    }

    private static void push(Deque<Snapshot> steps, Snapshot step) {
        steps.addLast(step);
        if (steps.size() > MAX_HISTORY) {
            steps.removeFirst();
        }
    }

    /** Moves one step from one stack to the other, shows that state and puts the cursor where it changed. */
    private void step(Deque<Snapshot> from, Deque<Snapshot> to) {
        Snapshot next = from.pollLast();
        if (next == null) {
            return;
        }
        push(to, new Snapshot(customName, text));
        boolean loreChanged = !next.text().equals(text);
        int cursor = loreChanged ? changeEnd(text, next.text()) : changeEnd(customName, next.name());
        customName = next.name();
        text = next.text();
        target = loreChanged ? Target.LORE : Target.NAME;
        restoreTarget = target;
        restoreCursor = cursor;
        lastKind = EditKind.OTHER;
        screen.onChanged(true);
        rebuild();
    }

    /** Returns where in {@code after} the difference from {@code before} ends. */
    private static int changeEnd(String before, String after) {
        int limit = Math.min(before.length(), after.length());
        int prefix = 0;
        while (prefix < limit && before.charAt(prefix) == after.charAt(prefix)) {
            prefix++;
        }
        int suffix = 0;
        while (suffix < limit - prefix
                && before.charAt(before.length() - 1 - suffix) == after.charAt(after.length() - 1 - suffix)) {
            suffix++;
        }
        return after.length() - suffix;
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
