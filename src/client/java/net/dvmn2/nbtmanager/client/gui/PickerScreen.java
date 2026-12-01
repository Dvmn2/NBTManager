package net.dvmn2.nbtmanager.client.gui;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * A paged, searchable list of entries shown over another screen: enchantments, attributes, markup flags or
 * presets. Picking an entry reports its value and returns to the parent; Esc or Cancel returns without a change.
 * When a delete handler is given, every row has a delete button that needs two clicks. Client thread only.
 *
 * @param <T> the type of the value an entry stands for
 */
public final class PickerScreen<T> extends Screen {

    private static final int MARGIN = 8;
    private static final int MAX_LIST_WIDTH = 360;
    private static final int TITLE_TOP = 8;
    private static final int SEARCH_TOP = 22;
    private static final int LIST_TOP = 46;
    private static final int FOOTER_HEIGHT = 30;
    private static final int FOOTER_BUTTON_OFFSET = 24;
    private static final int CONTROL_HEIGHT = 20;
    private static final int ROW_GAP = 2;
    private static final int SMALL_BUTTON = 20;
    private static final int CANCEL_BUTTON_WIDTH = 80;
    private static final int PAGE_LABEL_OFFSET = 48;
    private static final int PAGE_LABEL_SHIFT = 6;
    private static final int EMPTY_TEXT_OFFSET = 6;
    private static final int SEARCH_LENGTH = 64;
    private static final int COLOR_TEXT = 0xFFFFFFFF;
    private static final int COLOR_INFO = 0xFFAAAAAA;
    private static final String DELETE_MARK = "X";
    private static final String DELETE_CONFIRM_MARK = "?";

    /**
     * One selectable entry.
     *
     * @param value  what the entry stands for
     * @param label  the text of the row
     * @param search the text the search box looks in; stored in lower case
     * @param <V>    the type of the value
     */
    public record Entry<V>(V value, Text label, String search) {

        public Entry {
            search = search.toLowerCase(Locale.ROOT);
        }

        boolean matches(String needle) {
            return search.contains(needle);
        }
    }

    private final Screen parent;
    private final List<Entry<T>> entries;
    private final Consumer<T> onPick;
    private final @Nullable Consumer<T> onDelete;
    private final List<ButtonWidget> rows = new ArrayList<>();
    private @Nullable Entry<T> deleteArmed;
    private ButtonWidget previous;
    private ButtonWidget next;
    private Text pageText = Text.empty();
    private boolean noMatches;
    private String query = "";
    private int page;
    private int rowsPerPage;
    private int listLeft;
    private int listWidth;

    /**
     * Creates the picker.
     *
     * @param parent   the screen to return to
     * @param title    the heading
     * @param entries  every selectable entry, in display order
     * @param onPick   called with the chosen value before returning to {@code parent}
     * @param onDelete called with the value of an entry the player deleted, or null to hide the delete buttons
     */
    public PickerScreen(Screen parent, Text title, List<Entry<T>> entries, Consumer<T> onPick,
            @Nullable Consumer<T> onDelete) {
        super(title);
        this.parent = parent;
        this.entries = new ArrayList<>(entries);
        this.onPick = onPick;
        this.onDelete = onDelete;
    }

    @Override
    protected void init() {
        listWidth = Math.min(MAX_LIST_WIDTH, width - 2 * MARGIN);
        listLeft = (width - listWidth) / 2;
        rowsPerPage = Math.max(1, (height - LIST_TOP - FOOTER_HEIGHT) / (CONTROL_HEIGHT + ROW_GAP));

        TextFieldWidget search = new TextFieldWidget(textRenderer, listLeft, SEARCH_TOP, listWidth, CONTROL_HEIGHT,
                Text.empty());
        search.setMaxLength(SEARCH_LENGTH);
        search.setText(query);
        search.setChangedListener(value -> {
            query = value;
            page = 0;
            refreshList();
        });
        addDrawableChild(search);
        setInitialFocus(search);

        int footerTop = height - FOOTER_BUTTON_OFFSET;
        previous = addDrawableChild(ButtonWidget.builder(Text.literal("<"), pressed -> {
            page--;
            refreshList();
        }).dimensions(listLeft, footerTop, SMALL_BUTTON, CONTROL_HEIGHT).build());
        next = addDrawableChild(ButtonWidget.builder(Text.literal(">"), pressed -> {
            page++;
            refreshList();
        }).dimensions(listLeft + SMALL_BUTTON + ROW_GAP, footerTop, SMALL_BUTTON, CONTROL_HEIGHT).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("nbtmanager.button.cancel"), pressed -> close())
                .dimensions(listLeft + listWidth - CANCEL_BUTTON_WIDTH, footerTop, CANCEL_BUTTON_WIDTH,
                        CONTROL_HEIGHT)
                .build());

        rows.clear();
        refreshList();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawTextWithShadow(textRenderer, title, listLeft, TITLE_TOP, COLOR_TEXT);
        if (onDelete != null) {
            Text hint = Text.translatable("nbtmanager.picker.delete_hint");
            context.drawTextWithShadow(textRenderer, hint, listLeft + listWidth - textRenderer.getWidth(hint),
                    TITLE_TOP, COLOR_INFO);
        }
        if (noMatches) {
            context.drawTextWithShadow(textRenderer, Text.translatable("nbtmanager.picker.empty"), listLeft,
                    LIST_TOP + EMPTY_TEXT_OFFSET, COLOR_INFO);
        }
        context.drawTextWithShadow(textRenderer, pageText, listLeft + PAGE_LABEL_OFFSET,
                height - FOOTER_BUTTON_OFFSET + PAGE_LABEL_SHIFT, COLOR_TEXT);
    }

    @Override
    public void close() {
        if (client != null) {
            client.setScreen(parent);
        }
    }

    /** Rebuilds the visible rows and the pager for the current query and page. */
    private void refreshList() {
        for (ButtonWidget row : rows) {
            remove(row);
        }
        rows.clear();

        String needle = query.trim().toLowerCase(Locale.ROOT);
        List<Entry<T>> matching = new ArrayList<>();
        for (Entry<T> entry : entries) {
            if (needle.isEmpty() || entry.matches(needle)) {
                matching.add(entry);
            }
        }
        int pages = Math.max(1, (matching.size() + rowsPerPage - 1) / rowsPerPage);
        page = Math.max(0, Math.min(page, pages - 1));
        int from = page * rowsPerPage;
        int to = Math.min(matching.size(), from + rowsPerPage);
        int rowWidth = onDelete == null ? listWidth : listWidth - SMALL_BUTTON - ROW_GAP;
        for (int i = from; i < to; i++) {
            Entry<T> entry = matching.get(i);
            int rowTop = LIST_TOP + (i - from) * (CONTROL_HEIGHT + ROW_GAP);
            rows.add(addDrawableChild(ButtonWidget.builder(entry.label(), pressed -> pick(entry.value()))
                    .dimensions(listLeft, rowTop, rowWidth, CONTROL_HEIGHT)
                    .build()));
            if (onDelete != null) {
                String mark = entry.equals(deleteArmed) ? DELETE_CONFIRM_MARK : DELETE_MARK;
                rows.add(addDrawableChild(ButtonWidget.builder(Text.literal(mark).formatted(Formatting.RED),
                                pressed -> delete(entry))
                        .dimensions(listLeft + rowWidth + ROW_GAP, rowTop, SMALL_BUTTON, CONTROL_HEIGHT)
                        .build()));
            }
        }
        noMatches = matching.isEmpty();
        previous.active = page > 0;
        next.active = page < pages - 1;
        pageText = Text.translatable("nbtmanager.page", page + 1, pages);
    }

    private void pick(T value) {
        onPick.accept(value);
        close();
    }

    /** The first click arms the entry, the second one deletes it. */
    private void delete(Entry<T> entry) {
        if (onDelete == null) {
            return;
        }
        if (!entry.equals(deleteArmed)) {
            deleteArmed = entry;
            refreshList();
            return;
        }
        onDelete.accept(entry.value());
        entries.remove(entry);
        deleteArmed = null;
        refreshList();
    }
}
