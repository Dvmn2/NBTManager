package net.dvmn2.nbtmanager.client.gui.tab;

import net.dvmn2.nbtmanager.client.gui.EditorScreen;
import net.dvmn2.nbtmanager.client.gui.RegistryIds;
import net.dvmn2.nbtmanager.client.network.ComponentMode;
import net.dvmn2.nbtmanager.client.network.ItemData;
import net.dvmn2.nbtmanager.client.network.ItemPayload;
import net.dvmn2.nbtmanager.client.network.Tab;
import net.dvmn2.nbtmanager.client.state.NBTManagerState;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.EditBoxWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * One page of the editor. A tab keeps a mutable draft of its own section, lays it out as paged rows and
 * merges it into an {@link ItemData}. Client thread only.
 *
 * <p>{@link #merge} is lenient (unparsable input keeps the original value) so that dirty detection and the
 * preview never fail; {@link #validate} is strict and runs when the player presses Save.
 */
public abstract class EditorTab {

    /** Error key for a number that is missing or out of range. */
    protected static final String ERROR_NUMBER = "nbtmanager.error.number";
    /** Error key for an identifier that is malformed or unknown. */
    protected static final String ERROR_ID = "nbtmanager.error.id";
    /** Error key for a malformed list. */
    protected static final String ERROR_LIST = "nbtmanager.error.list";
    /** Error key for a duplicate entry. */
    protected static final String ERROR_DUPLICATE = "nbtmanager.error.duplicate";

    /** Height of one row reserved for a caption above a control, pixels. */
    protected static final int CAPTION_HEIGHT = 14;
    /** Height of one input control, pixels. */
    protected static final int CONTROL_HEIGHT = 18;
    /** Width of a square button, pixels. */
    protected static final int SMALL_BUTTON = 18;
    /** Gap between controls on a row, pixels. */
    protected static final int GAP = 2;
    /** Width reserved for the label of a labelled row, pixels. */
    protected static final int LABEL_WIDTH = 112;
    /** Gap between rows, pixels. */
    protected static final int ROW_GAP = 3;
    /** Default text field limit for identifiers and short values. */
    protected static final int ID_LENGTH = 256;

    private static final String PICKER_LABEL = "...";
    private static final int PAGER_HEIGHT = 22;
    private static final int PAGER_LABEL_OFFSET = 48;
    private static final int LABEL_TEXT_OFFSET = 5;
    private static final int LABEL_COLOR = 0xFFFFFFFF;
    private static final int ERROR_COLOR = 0xFFFF5555;
    private static final int FIELD_COLOR = 0xFFE0E0E0;

    /** A row of controls: its height and a builder that adds the widgets at a given y. */
    protected record Row(int height, IntConsumer builder) {
    }

    private record Label(int x, int y, Text text) {
    }

    protected final EditorScreen screen;
    protected final ItemPayload source;
    protected final NBTManagerState.Hello hello;
    private final List<Label> labels = new ArrayList<>();
    private int left;
    private int top;
    private int width;
    private int height;
    private int page;

    protected EditorTab(EditorScreen screen, ItemPayload source, NBTManagerState.Hello hello) {
        this.screen = screen;
        this.source = source;
        this.hello = hello;
    }

    /** Returns the tab this page edits. */
    public abstract Tab tab();

    /** Returns the rows for the current draft. */
    protected abstract List<Row> rows();

    /** Returns {@code base} with this tab's section replaced by the current draft. */
    public abstract ItemData merge(ItemData base);

    /** Returns the translation key of the first problem in the draft, or null when it is valid. */
    public @Nullable String validate() {
        return null;
    }

    /**
     * Returns the label of the button that switches between two views of this tab, or null when the tab has only
     * one view. The editor shows the button right of Cancel while this tab is active.
     */
    public @Nullable Text viewSwitchLabel() {
        return null;
    }

    /** Switches to the other view; called when the button of {@link #viewSwitchLabel()} is pressed. */
    public void switchView() {
        // A tab with a single view has nothing to switch.
    }

    /**
     * Offers a key press to the tab before the focused widget sees it; used for shortcuts that work on the whole
     * tab whichever widget has focus.
     *
     * @return true if the tab used the key
     */
    public boolean keyPressed(KeyInput input) {
        return false;
    }

    /** Returns true if the draft differs from the item the editor was opened on. */
    public final boolean isDirty() {
        return !merge(source.data()).equals(source.data());
    }

    /** Lays the tab out in the given region and adds its widgets to the screen. */
    public final void build(int left, int top, int width, int height) {
        this.left = left;
        this.top = top;
        this.width = width;
        this.height = height;
        rebuild();
    }

    /** Draws the labels of the current rows. */
    public final void renderLabels(DrawContext context) {
        for (Label label : labels) {
            context.drawTextWithShadow(screen.font(), label.text(), label.x(), label.y(), LABEL_COLOR);
        }
    }

    // ---------- Layout ----------

    /** Rebuilds the widgets of the current page after the draft's structure changed. */
    protected final void rebuild() {
        screen.clearContent();
        labels.clear();
        List<Row> rows = rows();
        List<Integer> starts = pageStarts(rows);
        page = Math.max(0, Math.min(page, starts.size() - 1));
        int end = page + 1 < starts.size() ? starts.get(page + 1) : rows.size();
        int rowTop = top;
        for (int i = starts.get(page); i < end; i++) {
            Row row = rows.get(i);
            row.builder().accept(rowTop);
            rowTop += row.height() + ROW_GAP;
        }
        if (starts.size() > 1) {
            buildPager(starts.size());
        }
    }

    /** Rebuilds and shows the last page; used after adding a row. */
    protected final void rebuildAtEnd() {
        page = Integer.MAX_VALUE;
        rebuild();
    }

    private List<Integer> pageStarts(List<Row> rows) {
        int total = 0;
        for (Row row : rows) {
            total += row.height() + ROW_GAP;
        }
        int available = total <= height ? height : height - PAGER_HEIGHT;
        List<Integer> starts = new ArrayList<>();
        starts.add(0);
        int used = 0;
        for (int i = 0; i < rows.size(); i++) {
            int need = rows.get(i).height() + ROW_GAP;
            if (used > 0 && used + need > available) {
                starts.add(i);
                used = 0;
            }
            used += need;
        }
        return starts;
    }

    private void buildPager(int pages) {
        int pagerTop = top + height - CONTROL_HEIGHT;
        ButtonWidget previous = button(left, pagerTop, SMALL_BUTTON, Text.literal("<"), () -> {
            page--;
            rebuild();
        });
        previous.active = page > 0;
        ButtonWidget next = button(left + SMALL_BUTTON + GAP, pagerTop, SMALL_BUTTON, Text.literal(">"), () -> {
            page++;
            rebuild();
        });
        next.active = page < pages - 1;
        label(left + PAGER_LABEL_OFFSET, pagerTop, Text.translatable("nbtmanager.page", page + 1, pages));
    }

    // ---------- Widget helpers ----------

    protected final int left() {
        return left;
    }

    protected final int contentWidth() {
        return width;
    }

    protected final int contentHeight() {
        return height;
    }

    /** Adds a label whose text is vertically centred on a control row starting at {@code rowTop}. */
    protected final void label(int labelLeft, int rowTop, Text text) {
        labels.add(new Label(labelLeft, rowTop + LABEL_TEXT_OFFSET, text));
    }

    protected final TextFieldWidget textField(int fieldLeft, int rowTop, int fieldWidth, String value, int maxLength,
            Consumer<String> onChange) {
        TextFieldWidget field = new TextFieldWidget(screen.font(), fieldLeft, rowTop, fieldWidth, CONTROL_HEIGHT,
                Text.empty());
        field.setMaxLength(Math.max(maxLength, value.length()));
        field.setText(value);
        field.setChangedListener(onChange);
        screen.addContent(field);
        return field;
    }

    /**
     * Adds a multi-line text box. Lines are separated by {@code '\n'}; the box wraps and scrolls on its own.
     */
    protected final EditBoxWidget editBox(int boxLeft, int rowTop, int boxWidth, int boxHeight, String value,
            int maxLength, Consumer<String> onChange) {
        EditBoxWidget box = EditBoxWidget.builder().build(screen.font(), boxWidth, boxHeight, Text.empty());
        box.setPosition(boxLeft, rowTop);
        box.setMaxLength(Math.max(maxLength, value.length()));
        box.setText(value);
        box.setChangeListener(onChange);
        screen.addContent(box);
        return box;
    }

    protected final ButtonWidget button(int buttonLeft, int rowTop, int buttonWidth, Text text, Runnable action) {
        ButtonWidget button = ButtonWidget.builder(text, pressed -> action.run())
                .dimensions(buttonLeft, rowTop, buttonWidth, CONTROL_HEIGHT)
                .build();
        screen.addContent(button);
        return button;
    }

    /** A labelled text field row; {@code textual} marks edits that change rendered text and need a preview. */
    protected final Row textRow(Text label, String value, int maxLength, @Nullable Predicate<String> filter,
            int fieldWidth, Consumer<String> setter, boolean textual) {
        return new Row(CONTROL_HEIGHT, rowTop -> {
            label(left, rowTop, label);
            int widthToUse = fieldWidth > 0 ? fieldWidth : width - LABEL_WIDTH;
            TextFieldWidget field = textField(left + LABEL_WIDTH, rowTop, widthToUse, value, maxLength, text -> {
                setter.accept(text);
                screen.onChanged(textual);
            });
            if (filter != null) {
                field.setTextPredicate(filter);
            }
        });
    }

    /** A labelled button that steps through {@code count} values and shows the current one. */
    protected final Row cycleRow(Text label, IntSupplier current, IntConsumer setter, int count,
            IntFunction<Text> names) {
        return new Row(CONTROL_HEIGHT, rowTop -> {
            label(left, rowTop, label);
            ButtonWidget[] holder = new ButtonWidget[1];
            holder[0] = button(left + LABEL_WIDTH, rowTop, width - LABEL_WIDTH,
                    names.apply(current.getAsInt()), () -> {
                        setter.accept((current.getAsInt() + 1) % count);
                        holder[0].setMessage(names.apply(current.getAsInt()));
                        screen.onChanged(false);
                    });
        });
    }

    /** A labelled ON/OFF toggle. */
    protected final Row toggleRow(Text label, BooleanSupplier current,
            Consumer<Boolean> setter) {
        return cycleRow(label, () -> current.getAsBoolean() ? 1 : 0, value -> setter.accept(value == 1), 2,
                value -> Text.translatable(value == 1 ? "nbtmanager.toggle.on" : "nbtmanager.toggle.off"));
    }

    /** A row that only shows a caption, used to title a group of rows. */
    protected final Row headingRow(Text text) {
        return new Row(CONTROL_HEIGHT, rowTop -> label(left, rowTop, text));
    }

    /**
     * A labelled button that steps through the three states of a data component. Changing the state rebuilds the
     * tab, because the rows of a component depend on it.
     */
    protected final Row modeRow(Text label, Supplier<ComponentMode> current, Consumer<ComponentMode> setter) {
        return new Row(CONTROL_HEIGHT, rowTop -> {
            label(left, rowTop, label);
            button(left + LABEL_WIDTH, rowTop, width - LABEL_WIDTH, modeText(current.get()), () -> {
                ComponentMode[] modes = ComponentMode.values();
                setter.accept(modes[(current.get().ordinal() + 1) % modes.length]);
                rebuild();
                screen.onChanged(false);
            });
        });
    }

    private static Text modeText(ComponentMode mode) {
        return Text.translatable("nbtmanager.mode." + mode.name().toLowerCase(Locale.ROOT));
    }

    /**
     * A labelled identifier field with a button that opens a picker over a registry.
     *
     * @param choices     supplies the entries of the picker when it opens
     * @param pickerTitle the picker's heading
     */
    protected final Row keyRow(Text label, String value, Consumer<String> setter,
            Supplier<List<RegistryIds.Choice>> choices, Text pickerTitle) {
        return new Row(CONTROL_HEIGHT, rowTop -> {
            label(left, rowTop, label);
            int fieldWidth = width - LABEL_WIDTH - SMALL_BUTTON - GAP;
            textField(left + LABEL_WIDTH, rowTop, fieldWidth, value, ID_LENGTH, text -> {
                setter.accept(text);
                screen.onChanged(false);
            });
            button(left + LABEL_WIDTH + fieldWidth + GAP, rowTop, SMALL_BUTTON, Text.literal(PICKER_LABEL), () ->
                    screen.openPicker(pickerTitle, choices.get(), Set.of(), id -> {
                        setter.accept(id.toString());
                        screen.onChanged(false);
                    }));
        });
    }

    /** Colours a field red when its text is not accepted. */
    protected static void markValid(TextFieldWidget field, boolean valid) {
        field.setEditableColor(valid ? FIELD_COLOR : ERROR_COLOR);
    }

    // ---------- Parsing helpers ----------

    protected static @Nullable String blankToNull(String text) {
        return text.isBlank() ? null : text;
    }

    protected static int parseInt(String text, int fallback) {
        Integer value = parseIntOrNull(text);
        return value == null ? fallback : value;
    }

    protected static @Nullable Integer parseIntOrNull(String text) {
        try {
            return Integer.valueOf(text.trim());
        } catch (NumberFormatException ex) {
            // Not a number: the caller decides whether that is an error or means "keep the original".
            return null;
        }
    }

    /** Blank means "no value"; unparsable text keeps {@code fallback}. */
    protected static @Nullable Integer parseOptionalInt(String text, @Nullable Integer fallback) {
        if (text.isBlank()) {
            return null;
        }
        Integer value = parseIntOrNull(text);
        return value == null ? fallback : value;
    }

    protected static double parseDouble(String text, double fallback) {
        try {
            double value = Double.parseDouble(text.trim());
            return Double.isFinite(value) ? value : fallback;
        } catch (NumberFormatException ex) {
            // Not a number: keep the fallback so that merging never fails.
            return fallback;
        }
    }

    protected static float parseFloat(String text, float fallback) {
        Float value = parseFloatOrNull(text);
        return value == null ? fallback : value;
    }

    /** Returns the number, or null when the text is not a finite number. */
    protected static @Nullable Float parseFloatOrNull(String text) {
        try {
            float value = Float.parseFloat(text.trim());
            return Float.isFinite(value) ? value : null;
        } catch (NumberFormatException ex) {
            // Not a number: the caller decides whether that is an error or means "keep the original".
            return null;
        }
    }

    /** Returns true if the text is empty or an identifier. */
    protected static boolean isIdOrBlank(String text) {
        return text.isBlank() || Identifier.tryParse(text.trim()) != null;
    }

    /** Returns the normalised identifier text, or an empty string for blank input. */
    protected static String idOrEmpty(String text) {
        return text.isBlank() ? "" : normalizeId(text);
    }

    /** Returns the normalised identifier text, or the trimmed input when it is not an identifier. */
    protected static String normalizeId(String text) {
        Identifier id = Identifier.tryParse(text.trim());
        return id == null ? text.trim() : id.toString();
    }
}
