package net.dvmn2.nbtmanager.client.gui;

import net.dvmn2.nbtmanager.client.gui.SymbolCatalog.Catalog;
import net.dvmn2.nbtmanager.client.gui.SymbolCatalog.Named;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * A table of Unicode symbols shown over the editor: a Unicode block (or a search by symbol name) fills a paged
 * grid, a click selects a symbol and the column on the right shows it with Copy and Insert buttons. The symbols
 * are gray and turn white under the cursor. Insert reports the symbol, escaped for MiniMessage, and returns to the
 * editor; Esc or Cancel returns without a change. The catalog is built on a worker thread; everything else runs
 * on the client thread only.
 *
 * <p>The arrow keys move the selection through the table and turn the page when it leaves the shown one. While the
 * search box has focus and holds text, Left and Right move its cursor instead.
 */
public final class SymbolsScreen extends Screen {

    private static final int COLUMNS = 16;
    private static final int MAX_ROWS = 16;
    private static final int CELL = 12;
    private static final int MARGIN = 8;
    private static final int SIDE_WIDTH = 112;
    private static final int TITLE_TOP = 8;
    private static final int CONTROL_TOP = 20;
    private static final int GRID_TOP = 44;
    private static final int FOOTER_BUTTON_OFFSET = 24;
    private static final int CONTROL_HEIGHT = 20;
    private static final int ROW_GAP = 4;
    private static final int SMALL_BUTTON = 20;
    private static final int PAGE_LABEL_OFFSET = 48;
    private static final int PAGE_LABEL_SHIFT = 6;
    private static final int SEARCH_LENGTH = 64;
    private static final int MAX_RESULTS = 4096;
    private static final int PREVIEW_SIZE = 40;
    private static final float PREVIEW_SCALE = 3f;
    private static final int INFO_GAP = 4;
    private static final int NAME_LINES = 3;
    private static final String MINIMESSAGE_ESCAPE = "\\";
    private static final int CODE_POINT_LESS_THAN = '<';
    private static final int CODE_POINT_BACKSLASH = '\\';
    private static final int COLOR_TEXT = 0xFFFFFFFF;
    private static final int COLOR_INFO = 0xFFAAAAAA;
    private static final int COLOR_SYMBOL = 0xFF808080;
    private static final int COLOR_CELL_HOVER = 0x40FFFFFF;
    private static final int COLOR_CELL_SELECTED = 0x80FFAA00;
    private static final int COLOR_PREVIEW_BACKGROUND = 0xFF202020;

    private final Screen parent;
    private final Consumer<String> onInsert;
    private @Nullable Catalog catalog;
    private boolean catalogFailed;
    private int blockIndex;
    private String query = "";
    private int[] shown = new int[0];
    private int page;
    private int rowsPerPage = MAX_ROWS;
    private int selected = -1;
    private boolean copied;
    private Text[] cellText = new Text[0];
    private int[] cellWidth = new int[0];
    private @Nullable TextFieldWidget searchField;
    private ButtonWidget blockButton;
    private ButtonWidget previous;
    private ButtonWidget next;
    private ButtonWidget copyButton;
    private ButtonWidget insertButton;
    private Text pageText = Text.empty();
    private int gridLeft;
    private int sideLeft;

    /**
     * Creates the screen.
     *
     * @param parent   the screen to return to
     * @param onInsert called with the chosen symbol, escaped for MiniMessage, before returning to {@code parent}
     */
    public SymbolsScreen(Screen parent, Consumer<String> onInsert) {
        super(Text.translatable("nbtmanager.symbols.title"));
        this.parent = parent;
        this.onInsert = onInsert;
    }

    @Override
    protected void init() {
        int panelWidth = COLUMNS * CELL + MARGIN + SIDE_WIDTH;
        gridLeft = (width - panelWidth) / 2;
        sideLeft = gridLeft + COLUMNS * CELL + MARGIN;
        rowsPerPage = Math.max(1, Math.min(MAX_ROWS, (height - GRID_TOP - FOOTER_BUTTON_OFFSET - ROW_GAP) / CELL));

        addTopControls();
        addFooterControls();
        if (catalog == null) {
            startCatalogLoad();
        }
        refresh();
    }

    private void addTopControls() {
        blockButton = addDrawableChild(ButtonWidget.builder(Text.empty(), pressed -> openBlocks())
                .dimensions(gridLeft, CONTROL_TOP, COLUMNS * CELL, CONTROL_HEIGHT)
                .build());
        TextFieldWidget search = new TextFieldWidget(textRenderer, sideLeft, CONTROL_TOP, SIDE_WIDTH, CONTROL_HEIGHT,
                Text.translatable("nbtmanager.symbols.search"));
        search.setMaxLength(SEARCH_LENGTH);
        search.setText(query);
        search.setChangedListener(value -> {
            query = value;
            page = 0;
            selected = -1;
            copied = false;
            refresh();
        });
        addDrawableChild(search);
        searchField = search;
        setInitialFocus(search);
    }

    private void addFooterControls() {
        int footerTop = height - FOOTER_BUTTON_OFFSET;
        previous = addDrawableChild(ButtonWidget.builder(Text.literal("<"), pressed -> turnPage(-1))
                .dimensions(gridLeft, footerTop, SMALL_BUTTON, CONTROL_HEIGHT).build());
        next = addDrawableChild(ButtonWidget.builder(Text.literal(">"), pressed -> turnPage(1))
                .dimensions(gridLeft + SMALL_BUTTON + ROW_GAP, footerTop, SMALL_BUTTON, CONTROL_HEIGHT).build());

        int halfWidth = (SIDE_WIDTH - ROW_GAP) / 2;
        copyButton = addDrawableChild(ButtonWidget.builder(Text.translatable("nbtmanager.symbols.copy"),
                        pressed -> copySelected())
                .dimensions(sideLeft, footerTop - CONTROL_HEIGHT - ROW_GAP, halfWidth, CONTROL_HEIGHT).build());
        insertButton = addDrawableChild(ButtonWidget.builder(Text.translatable("nbtmanager.symbols.insert"),
                        pressed -> insertSelected())
                .dimensions(sideLeft + halfWidth + ROW_GAP, footerTop - CONTROL_HEIGHT - ROW_GAP,
                        SIDE_WIDTH - halfWidth - ROW_GAP, CONTROL_HEIGHT).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("nbtmanager.button.cancel"), pressed -> close())
                .dimensions(sideLeft, footerTop, SIDE_WIDTH, CONTROL_HEIGHT).build());
    }

    private void startCatalogLoad() {
        catalogFailed = false;
        SymbolCatalog.load().whenComplete((loaded, failure) -> {
            if (client == null) {
                return;
            }
            if (failure == null) {
                client.execute(() -> onCatalog(loaded));
            } else {
                client.execute(this::onCatalogFailed);
            }
        });
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawTextWithShadow(textRenderer, title, gridLeft, TITLE_TOP, COLOR_TEXT);
        context.drawTextWithShadow(textRenderer, Text.translatable("nbtmanager.symbols.search"), sideLeft, TITLE_TOP,
                COLOR_INFO);
        renderGrid(context, mouseX, mouseY);
        renderSelection(context);
        context.drawTextWithShadow(textRenderer, pageText, gridLeft + PAGE_LABEL_OFFSET,
                height - FOOTER_BUTTON_OFFSET + PAGE_LABEL_SHIFT, COLOR_TEXT);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (super.mouseClicked(click, doubled)) {
            return true;
        }
        int index = indexAt(click.x(), click.y());
        if (index < 0) {
            return false;
        }
        selected = shown[index];
        copied = false;
        updateButtons();
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int step = arrowStep(input.key());
        if (step != 0 && !searchKeepsKey(input.key()) && moveSelection(step)) {
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (vertical != 0) {
            turnPage(vertical < 0 ? 1 : -1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override
    public void close() {
        if (client != null) {
            client.setScreen(parent);
        }
    }

    // ---------- Data ----------

    private void onCatalog(Catalog loaded) {
        catalog = loaded;
        refresh();
    }

    private void onCatalogFailed() {
        catalogFailed = true;
        refresh();
    }

    /** Recomputes the shown symbols for the current block or query, and rebuilds the page. */
    private void refresh() {
        Catalog loaded = catalog;
        if (loaded == null) {
            shown = new int[0];
        } else if (query.isBlank()) {
            blockIndex = Math.max(0, Math.min(blockIndex, loaded.blocks().size() - 1));
            shown = loaded.blocks().get(blockIndex).codePoints();
        } else {
            shown = search(loaded, query.trim().toLowerCase(Locale.ROOT));
        }
        int pages = pageCount();
        page = Math.max(0, Math.min(page, pages - 1));
        int from = page * pageSize();
        int to = Math.min(shown.length, from + pageSize());
        cellText = new Text[Math.max(0, to - from)];
        cellWidth = new int[cellText.length];
        for (int i = 0; i < cellText.length; i++) {
            cellText[i] = Text.literal(SymbolCatalog.text(shown[from + i]));
            cellWidth[i] = textRenderer.getWidth(cellText[i]);
        }
        blockButton.setMessage(loaded == null
                ? Text.translatable(catalogFailed ? "nbtmanager.symbols.failed" : "nbtmanager.symbols.loading")
                : Text.translatable("nbtmanager.symbols.block", loaded.blocks().get(blockIndex).label()));
        blockButton.active = loaded != null && query.isBlank();
        previous.active = page > 0;
        next.active = page < pages - 1;
        pageText = Text.translatable("nbtmanager.page", page + 1, pages);
        updateButtons();
    }

    private static int[] search(Catalog loaded, String needle) {
        int[] found = new int[Math.min(MAX_RESULTS, loaded.named().size())];
        int count = 0;
        for (Named entry : loaded.named()) {
            if (entry.name().contains(needle)) {
                found[count++] = entry.codePoint();
                if (count == MAX_RESULTS) {
                    break;
                }
            }
        }
        return Arrays.copyOf(found, count);
    }

    private void openBlocks() {
        Catalog loaded = catalog;
        if (loaded == null) {
            return;
        }
        List<PickerScreen.Entry<Integer>> entries = new ArrayList<>();
        for (int i = 0; i < loaded.blocks().size(); i++) {
            String label = loaded.blocks().get(i).label();
            entries.add(new PickerScreen.Entry<>(i, Text.literal(label), label));
        }
        client.setScreen(new PickerScreen<>(this, Text.translatable("nbtmanager.symbols.block_picker"), entries,
                index -> {
                    blockIndex = index;
                    page = 0;
                    selected = -1;
                    copied = false;
                }, null));
    }

    /** The change of the selected position for an arrow key: one cell sideways, one row up or down; 0 otherwise. */
    private static int arrowStep(int key) {
        return switch (key) {
            case GLFW.GLFW_KEY_LEFT -> -1;
            case GLFW.GLFW_KEY_RIGHT -> 1;
            case GLFW.GLFW_KEY_UP -> -COLUMNS;
            case GLFW.GLFW_KEY_DOWN -> COLUMNS;
            default -> 0;
        };
    }

    /** True if the focused search box needs the key to move its own cursor. */
    private boolean searchKeepsKey(int key) {
        boolean sideways = key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT;
        return sideways && searchField != null && searchField.isFocused() && !query.isEmpty();
    }

    /**
     * Moves the selection by {@code step} positions in the shown symbols, stopping at the first and the last one,
     * and shows the page it lands on. Without a selection, the first symbol of the page is selected.
     *
     * @return true if there was a symbol to select
     */
    private boolean moveSelection(int step) {
        if (shown.length == 0) {
            return false;
        }
        int index = indexOfSelected();
        int target = index < 0 ? page * pageSize()
                : Math.max(0, Math.min(shown.length - 1, index + step));
        selected = shown[target];
        copied = false;
        page = target / pageSize();
        refresh();
        return true;
    }

    private int indexOfSelected() {
        for (int i = 0; i < shown.length; i++) {
            if (shown[i] == selected) {
                return i;
            }
        }
        return -1;
    }

    private void turnPage(int direction) {
        int target = page + direction;
        if (target < 0 || target >= pageCount()) {
            return;
        }
        page = target;
        refresh();
    }

    private int pageSize() {
        return rowsPerPage * COLUMNS;
    }

    private int pageCount() {
        return Math.max(1, (shown.length + pageSize() - 1) / pageSize());
    }

    // ---------- Actions ----------

    private void copySelected() {
        if (selected < 0 || client == null) {
            return;
        }
        client.keyboard.setClipboard(SymbolCatalog.text(selected));
        copied = true;
        updateButtons();
    }

    private void insertSelected() {
        if (selected < 0) {
            return;
        }
        onInsert.accept(escaped(selected));
        close();
    }

    /** Escapes the two characters MiniMessage would treat as markup. */
    private static String escaped(int codePoint) {
        String text = SymbolCatalog.text(codePoint);
        if (codePoint == CODE_POINT_LESS_THAN || codePoint == CODE_POINT_BACKSLASH) {
            return MINIMESSAGE_ESCAPE + text;
        }
        return text;
    }

    private void updateButtons() {
        boolean has = selected >= 0;
        copyButton.active = has;
        insertButton.active = has;
        copyButton.setMessage(Text.translatable(copied ? "nbtmanager.symbols.copied" : "nbtmanager.symbols.copy"));
    }

    // ---------- Drawing ----------

    private int indexAt(double mouseX, double mouseY) {
        int column = (int) Math.floor((mouseX - gridLeft) / CELL);
        int row = (int) Math.floor((mouseY - GRID_TOP) / CELL);
        if (mouseX < gridLeft || mouseY < GRID_TOP || column >= COLUMNS || row >= rowsPerPage) {
            return -1;
        }
        int index = page * pageSize() + row * COLUMNS + column;
        return index < shown.length ? index : -1;
    }

    private void renderGrid(DrawContext context, int mouseX, int mouseY) {
        if (catalog != null && shown.length == 0) {
            context.drawTextWithShadow(textRenderer, Text.translatable("nbtmanager.symbols.empty"), gridLeft,
                    GRID_TOP, COLOR_INFO);
            return;
        }
        int hovered = indexAt(mouseX, mouseY);
        int from = page * pageSize();
        for (int i = 0; i < cellText.length; i++) {
            int x = gridLeft + (i % COLUMNS) * CELL;
            int y = GRID_TOP + (i / COLUMNS) * CELL;
            boolean isSelected = shown[from + i] == selected;
            boolean isHovered = from + i == hovered;
            if (isSelected) {
                context.fill(x, y, x + CELL, y + CELL, COLOR_CELL_SELECTED);
            } else if (isHovered) {
                context.fill(x, y, x + CELL, y + CELL, COLOR_CELL_HOVER);
            }
            context.drawTextWithShadow(textRenderer, cellText[i], x + (CELL - cellWidth[i]) / 2,
                    y + (CELL - textRenderer.fontHeight) / 2, isSelected || isHovered ? COLOR_TEXT : COLOR_SYMBOL);
        }
    }

    private void renderSelection(DrawContext context) {
        context.fill(sideLeft, GRID_TOP, sideLeft + PREVIEW_SIZE, GRID_TOP + PREVIEW_SIZE, COLOR_PREVIEW_BACKGROUND);
        if (selected < 0) {
            context.drawTextWithShadow(textRenderer, Text.translatable("nbtmanager.symbols.none"),
                    sideLeft + PREVIEW_SIZE + INFO_GAP, GRID_TOP, COLOR_INFO);
            return;
        }
        Text symbol = Text.literal(SymbolCatalog.text(selected));
        float glyphWidth = textRenderer.getWidth(symbol) * PREVIEW_SCALE;
        float glyphHeight = textRenderer.fontHeight * PREVIEW_SCALE;
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(sideLeft + (PREVIEW_SIZE - glyphWidth) / 2f,
                GRID_TOP + (PREVIEW_SIZE - glyphHeight) / 2f);
        context.getMatrices().scale(PREVIEW_SCALE, PREVIEW_SCALE);
        context.drawTextWithShadow(textRenderer, symbol, 0, 0, COLOR_TEXT);
        context.getMatrices().popMatrix();

        int infoLeft = sideLeft + PREVIEW_SIZE + INFO_GAP;
        context.drawTextWithShadow(textRenderer,
                Text.literal(String.format(Locale.ROOT, "U+%04X", selected)), infoLeft, GRID_TOP, COLOR_TEXT);
        String name = Character.getName(selected);
        if (name == null) {
            return;
        }
        List<OrderedText> lines = textRenderer.wrapLines(Text.literal(name), SIDE_WIDTH - PREVIEW_SIZE - INFO_GAP);
        for (int i = 0; i < Math.min(NAME_LINES, lines.size()); i++) {
            context.drawTextWithShadow(textRenderer, lines.get(i), infoLeft,
                    GRID_TOP + (i + 1) * (textRenderer.fontHeight + 1), COLOR_INFO);
        }
    }
}
