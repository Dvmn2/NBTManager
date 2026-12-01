package net.dvmn2.nbtmanager.client.gui;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

/**
 * A paged, searchable list of registry entries (enchantments or attributes) shown over the editor. Picking an
 * entry reports its identifier and returns to the editor; Esc or Cancel returns without a change. Client thread
 * only.
 */
public final class RegistryPickerScreen extends Screen {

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
    private static final int SEARCH_LENGTH = 64;
    private static final int COLOR_TEXT = 0xFFFFFFFF;

    private final Screen parent;
    private final List<RegistryIds.Choice> choices;
    private final Set<Identifier> used;
    private final Consumer<Identifier> onPick;
    private final List<ButtonWidget> rows = new ArrayList<>();
    private ButtonWidget previous;
    private ButtonWidget next;
    private Text pageText = Text.empty();
    private String query = "";
    private int page;
    private int rowsPerPage;
    private int listLeft;
    private int listWidth;

    /**
     * Creates the picker.
     *
     * @param parent  the screen to return to
     * @param title   the heading
     * @param choices every selectable entry, in display order
     * @param used    identifiers to mark as already present
     * @param onPick  called with the chosen identifier before returning to {@code parent}
     */
    public RegistryPickerScreen(Screen parent, Text title, List<RegistryIds.Choice> choices, Set<Identifier> used,
            Consumer<Identifier> onPick) {
        super(title);
        this.parent = parent;
        this.choices = choices;
        this.used = used;
        this.onPick = onPick;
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
        List<RegistryIds.Choice> matching = new ArrayList<>();
        for (RegistryIds.Choice choice : choices) {
            if (needle.isEmpty() || choice.matches(needle)) {
                matching.add(choice);
            }
        }
        int pages = Math.max(1, (matching.size() + rowsPerPage - 1) / rowsPerPage);
        page = Math.max(0, Math.min(page, pages - 1));
        int from = page * rowsPerPage;
        int to = Math.min(matching.size(), from + rowsPerPage);
        for (int i = from; i < to; i++) {
            RegistryIds.Choice choice = matching.get(i);
            int rowTop = LIST_TOP + (i - from) * (CONTROL_HEIGHT + ROW_GAP);
            ButtonWidget row = ButtonWidget.builder(label(choice), pressed -> pick(choice.id()))
                    .dimensions(listLeft, rowTop, listWidth, CONTROL_HEIGHT)
                    .build();
            rows.add(addDrawableChild(row));
        }
        previous.active = page > 0;
        next.active = page < pages - 1;
        pageText = Text.translatable("nbtmanager.page", page + 1, pages);
    }

    private Text label(RegistryIds.Choice choice) {
        boolean isUsed = used.contains(choice.id());
        MutableText name = choice.name().copy();
        if (isUsed) {
            name.formatted(Formatting.GREEN);
        }
        MutableText label = Text.empty().append(name)
                .append(Text.literal("  " + choice.id()).formatted(Formatting.GRAY));
        if (isUsed) {
            label.append(Text.literal("  ")).append(Text.translatable("nbtmanager.picker.used")
                    .formatted(Formatting.GREEN));
        }
        return label;
    }

    private void pick(Identifier id) {
        onPick.accept(id);
        close();
    }
}
