package net.dvmn2.nbtmanager.client.gui;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.dvmn2.nbtmanager.client.gui.tab.AttributesTab;
import net.dvmn2.nbtmanager.client.gui.tab.DataTab;
import net.dvmn2.nbtmanager.client.gui.tab.EditorTab;
import net.dvmn2.nbtmanager.client.gui.tab.EnchantmentsTab;
import net.dvmn2.nbtmanager.client.gui.tab.EquipmentTab;
import net.dvmn2.nbtmanager.client.gui.tab.FoodTab;
import net.dvmn2.nbtmanager.client.gui.tab.GeneralTab;
import net.dvmn2.nbtmanager.client.gui.tab.LoreTab;
import net.dvmn2.nbtmanager.client.gui.tab.MaterialTab;
import net.dvmn2.nbtmanager.client.gui.tab.SpecialTab;
import net.dvmn2.nbtmanager.client.gui.tab.TooltipTab;
import net.dvmn2.nbtmanager.client.gui.tab.WeaponTab;
import net.dvmn2.nbtmanager.client.network.EditResult;
import net.dvmn2.nbtmanager.client.network.ItemData;
import net.dvmn2.nbtmanager.client.network.ItemPayload;
import net.dvmn2.nbtmanager.client.network.NBTManagerProtocol;
import net.dvmn2.nbtmanager.client.network.PreviewRequestPayload;
import net.dvmn2.nbtmanager.client.network.PreviewResponsePayload;
import net.dvmn2.nbtmanager.client.network.SavePayload;
import net.dvmn2.nbtmanager.client.network.SpecialData;
import net.dvmn2.nbtmanager.client.network.Tab;
import net.dvmn2.nbtmanager.client.state.NBTManagerState;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryOps;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.text.TextCodecs;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * The item editor: tab buttons on the left, the active tab in the middle, an approximate item preview on the
 * right and Save / Cancel at the bottom, followed by the view switch of the active tab when it has one. Client
 * thread only.
 *
 * <p>Edits live only in the tabs' drafts until Save; the server validates them again and answers with a
 * result that closes the screen on success.
 */
public final class EditorScreen extends Screen {

    private static final Logger LOGGER = LoggerFactory.getLogger("nbtmanager");
    private static final int MARGIN = 8;
    private static final int TAB_BUTTON_WIDTH = 92;
    private static final int BUTTON_HEIGHT = 20;
    private static final int BUTTON_GAP = 2;
    private static final int HEADER_HEIGHT = 28;
    private static final int FOOTER_HEIGHT = 40;
    private static final int HEADER_TEXT_Y = 10;
    private static final int STATUS_OFFSET = 38;
    private static final int FOOTER_BUTTON_OFFSET = 24;
    private static final int SAVE_BUTTON_WIDTH = 120;
    private static final int CANCEL_BUTTON_WIDTH = 80;
    private static final int VIEW_BUTTON_WIDTH = 140;
    private static final int PREVIEW_WIDTH = 170;
    private static final int PREVIEW_PADDING = 4;
    private static final int PREVIEW_ICON_SIZE = 22;
    private static final int LINE_HEIGHT = 10;
    private static final int MIN_WIDTH_FOR_PREVIEW = 560;
    private static final int PREVIEW_DEBOUNCE_TICKS = 6;
    private static final int PREVIEW_CACHE_LIMIT = 512;
    private static final String LINE_FEED = "\n";
    private static final int MAX_PREVIEW_TEXTS = NBTManagerProtocol.MAX_PREVIEW_ENTRIES;
    private static final int SAVE_TIMEOUT_TICKS = 100;
    private static final int COLOR_TEXT = 0xFFFFFFFF;
    private static final int COLOR_ERROR = 0xFFFF5555;
    private static final int COLOR_INFO = 0xFFAAAAAA;
    private static final int COLOR_PANEL = 0xF0100010;

    private final @Nullable Screen parent;
    private final ItemPayload source;
    private final ItemStack baseStack;
    private final List<EditorTab> tabs = new ArrayList<>();
    private final List<ClickableWidget> contentWidgets = new ArrayList<>();
    private final Map<EditorTab, ButtonWidget> tabButtons = new LinkedHashMap<>();
    private final Map<String, List<Text>> previewCache = new HashMap<>();
    private final @Nullable EditorTab firstTab;
    private @Nullable EditorTab currentTab;
    private ButtonWidget saveButton;
    private ButtonWidget viewButton;
    private List<OrderedText> previewLines = List.of();
    private ItemStack previewStack;
    private List<PreviewRequestPayload.Entry> pendingEntries = List.of();
    private Text status = Text.empty();
    private int statusColor = COLOR_INFO;
    private int contentLeft;
    private int contentTop;
    private int contentWidth;
    private int contentHeight;
    private int previewLeft;
    private boolean previewVisible;
    private boolean confirmDiscard;
    private boolean saving;
    private int saveTimeoutTicks;
    private int previewDebounceTicks = -1;
    private int nextRequestId = 1;
    private int pendingRequestId = -1;
    private boolean previewFailureLogged;

    /**
     * Creates the editor.
     *
     * @param parent    the screen to return to, or null for the game
     * @param source    the item snapshot from the server
     * @param baseStack copy of the client's item, the base of the preview
     * @param hello     the server's limits
     */
    public EditorScreen(@Nullable Screen parent, ItemPayload source, ItemStack baseStack,
                        NBTManagerState.Hello hello) {
        super(Text.translatable("nbtmanager.screen.title"));
        this.parent = parent;
        this.source = source;
        this.baseStack = baseStack;
        this.previewStack = baseStack;
        int mask = source.tabMask();
        if (Tab.GENERAL.isIn(mask)) {
            tabs.add(new GeneralTab(this, source, hello));
        }
        if (Tab.LORE.isIn(mask)) {
            tabs.add(new LoreTab(this, source, hello));
        }
        if (Tab.ENCHANTMENTS.isIn(mask)) {
            tabs.add(new EnchantmentsTab(this, source, hello));
        }
        if (Tab.ATTRIBUTES.isIn(mask)) {
            tabs.add(new AttributesTab(this, source, hello));
        }
        if (Tab.TOOLTIP.isIn(mask)) {
            tabs.add(new TooltipTab(this, source, hello));
        }
        if (Tab.DATA.isIn(mask)) {
            tabs.add(new DataTab(this, source, hello));
        }
        addSpecialTab(mask, hello);
        if (Tab.EQUIPMENT.isIn(mask)) {
            tabs.add(new EquipmentTab(this, source, hello));
        }
        if (Tab.FOOD.isIn(mask)) {
            tabs.add(new FoodTab(this, source, hello));
        }
        if (Tab.WEAPON.isIn(mask)) {
            tabs.add(new WeaponTab(this, source, hello));
        }
        // An item that cannot change its type gets no tab, whatever the permission says.
        if (Tab.MATERIAL.isIn(mask) && !source.data().material().options().isEmpty()) {
            tabs.add(new MaterialTab(this, source, hello));
        }
        firstTab = tabs.isEmpty() ? null : tabs.get(0);
        currentTab = firstTab;
    }

    /** Adds the Special tab when the player may use it and the item has at least one property it edits. */
    private void addSpecialTab(int mask, NBTManagerState.Hello hello) {
        SpecialData special = source.data().special();
        boolean hasPart = special.potion() != null || special.stew() != null || special.book() != null
                || special.skull() != null || special.compass() != null || special.horn() != null
                || special.axolotl() != null || special.fish() != null || special.rocket() != null
                || special.star() != null || special.banner() != null;
        if (Tab.SPECIAL.isIn(mask) && hasPart) {
            tabs.add(new SpecialTab(this, source, hello));
        }
    }

    // ---------- API for tabs ----------

    /**
     * Adds a widget of the active tab; removed again by {@link #clearContent()}.
     */
    public <T extends ClickableWidget> T addContent(T widget) {
        contentWidgets.add(widget);
        return addDrawableChild(widget);
    }

    /**
     * Removes every widget of the active tab.
     */
    public void clearContent() {
        for (ClickableWidget widget : contentWidgets) {
            remove(widget);
        }
        contentWidgets.clear();
    }

    /**
     * Returns the font; valid once the screen is initialised.
     */
    public TextRenderer font() {
        return textRenderer;
    }

    /**
     * Called by a tab after the draft changed.
     *
     * @param textual true if the change affects rendered text, so the server should render a new preview
     */
    public void onChanged(boolean textual) {
        confirmDiscard = false;
        refreshPreview();
        if (textual) {
            previewDebounceTicks = PREVIEW_DEBOUNCE_TICKS;
        }
    }

    // ---------- Server replies ----------

    /**
     * Handles the outcome of the save request.
     *
     * @param result  the outcome
     * @param problem why the server rejected the data, or null when it gave no reason
     */
    public void onResult(EditResult result, @Nullable Text problem) {
        saving = false;
        if (saveButton != null) {
            saveButton.active = true;
        }
        if (result == EditResult.SUCCESS) {
            leave();
            return;
        }
        setStatus(Text.translatable(result.getTranslationKey(), problem == null ? Text.empty() : problem), COLOR_ERROR);
    }

    /**
     * Opens the registry picker over the editor; the editor is shown again when the player picks or cancels.
     *
     * @param title   the picker's heading
     * @param choices every selectable entry
     * @param used    identifiers to mark as already present
     * @param onPick  called with the chosen identifier before the editor is shown again
     */
    public void openPicker(Text title, List<RegistryIds.Choice> choices, Set<Identifier> used,
            Consumer<Identifier> onPick) {
        List<PickerScreen.Entry<Identifier>> entries = choices.stream()
                .map(choice -> choice.toEntry(used.contains(choice.id())))
                .toList();
        open(parent -> new PickerScreen<>(parent, title, entries, onPick, null));
    }

    /**
     * Shows a screen over the editor. The editor keeps its drafts and rebuilds itself from them when the
     * screen returns to it.
     *
     * @param factory creates the screen; receives the editor to return to
     */
    public void open(Function<Screen, Screen> factory) {
        if (client != null) {
            client.setScreen(factory.apply(this));
        }
    }

    /**
     * Applies rendered preview texts.
     */
    public void onPreviewResponse(PreviewResponsePayload payload) {
        if (payload.requestId() != pendingRequestId || payload.json().size() != pendingEntries.size()
                || client == null || client.world == null) {
            return;
        }
        if (previewCache.size() > PREVIEW_CACHE_LIMIT) {
            previewCache.clear();
        }
        for (int i = 0; i < pendingEntries.size(); i++) {
            PreviewRequestPayload.Entry entry = pendingEntries.get(i);
            List<Text> rendered = parseJson(payload.json().get(i), entry.kind() == ItemPreview.KIND_LORE_BLOCK);
            if (!rendered.isEmpty()) {
                previewCache.put(cacheKey(entry.kind(), entry.text()), rendered);
            }
        }
        refreshPreview();
    }

    // ---------- Screen ----------

    @Override
    protected void init() {
        contentWidgets.clear();
        tabButtons.clear();
        if (firstTab == null) {
            leave();
            return;
        }
        previewVisible = width >= MIN_WIDTH_FOR_PREVIEW;
        contentLeft = MARGIN + TAB_BUTTON_WIDTH + MARGIN;
        contentTop = HEADER_HEIGHT;
        int previewReserve = previewVisible ? PREVIEW_WIDTH + MARGIN : 0;
        contentWidth = width - contentLeft - previewReserve - MARGIN;
        contentHeight = height - HEADER_HEIGHT - FOOTER_HEIGHT;
        previewLeft = width - PREVIEW_WIDTH - MARGIN;

        addTabButtons();
        addFooterButtons();

        currentTab.build(contentLeft, contentTop, contentWidth, contentHeight);
        refreshPreview();
        // The texts the item already has are rendered by the server too; without this the preview shows their
        // source until the first edit.
        if (previewDebounceTicks <= 0) {
            previewDebounceTicks = 1;
        }
    }

    private void addTabButtons() {
        int buttonTop = contentTop;
        for (EditorTab tab : tabs) {
            ButtonWidget button = ButtonWidget.builder(Text.translatable(tab.tab().getTranslationKey()),
                            pressed -> selectTab(tab))
                    .dimensions(MARGIN, buttonTop, TAB_BUTTON_WIDTH, BUTTON_HEIGHT)
                    .build();
            button.active = tab != currentTab;
            tabButtons.put(tab, addDrawableChild(button));
            buttonTop += BUTTON_HEIGHT + BUTTON_GAP;
        }
    }

    private void addFooterButtons() {
        int footerTop = height - FOOTER_BUTTON_OFFSET;
        saveButton = addDrawableChild(ButtonWidget.builder(Text.translatable("nbtmanager.button.save"),
                        pressed -> save())
                .dimensions(contentLeft, footerTop, SAVE_BUTTON_WIDTH, BUTTON_HEIGHT)
                .build());
        saveButton.active = !saving;
        // Cancel asks for confirmation like Esc does when there are unsaved changes.
        addDrawableChild(ButtonWidget.builder(Text.translatable("nbtmanager.button.cancel"), pressed -> close())
                .dimensions(contentLeft + SAVE_BUTTON_WIDTH + MARGIN, footerTop, CANCEL_BUTTON_WIDTH, BUTTON_HEIGHT)
                .build());

        int viewLeft = contentLeft + SAVE_BUTTON_WIDTH + MARGIN + CANCEL_BUTTON_WIDTH + MARGIN;
        viewButton = addDrawableChild(ButtonWidget.builder(Text.empty(), pressed -> switchView())
                .dimensions(viewLeft, footerTop, VIEW_BUTTON_WIDTH, BUTTON_HEIGHT)
                .tooltip(Tooltip.of(Text.translatable("nbtmanager.view.tooltip")))
                .build());
        updateViewButton();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawTextWithShadow(textRenderer,
                Text.translatable("nbtmanager.screen.header", baseStack.getName()),
                MARGIN, HEADER_TEXT_Y, COLOR_TEXT);
        if (currentTab != null) {
            currentTab.renderLabels(context);
        }
        context.drawTextWithShadow(textRenderer, status, contentLeft, height - STATUS_OFFSET, statusColor);
        if (previewVisible) {
            renderPreview(context);
        }
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (currentTab != null && currentTab.keyPressed(input)) {
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public void tick() {
        super.tick();
        if (previewDebounceTicks > 0 && --previewDebounceTicks == 0) {
            requestPreview();
        }
        if (saving && --saveTimeoutTicks <= 0) {
            saving = false;
            saveButton.active = true;
            setStatus(Text.translatable("nbtmanager.status.timeout"), COLOR_ERROR);
        }
    }

    @Override
    public void close() {
        if (!confirmDiscard && !saving && isDirty()) {
            confirmDiscard = true;
            setStatus(Text.translatable("nbtmanager.status.unsaved"), COLOR_ERROR);
            return;
        }
        leave();
    }

    // ---------- Internals ----------

    private void leave() {
        if (client != null) {
            client.setScreen(parent);
        }
    }

    private void selectTab(EditorTab tab) {
        currentTab = tab;
        confirmDiscard = false;
        tabButtons.forEach((candidate, button) -> button.active = candidate != tab);
        updateViewButton();
        tab.build(contentLeft, contentTop, contentWidth, contentHeight);
    }

    private void switchView() {
        if (currentTab != null) {
            currentTab.switchView();
            updateViewButton();
        }
    }

    /** Shows the view switch of the active tab, or hides the button when the tab has none. */
    private void updateViewButton() {
        Text label = currentTab == null ? null : currentTab.viewSwitchLabel();
        viewButton.visible = label != null;
        if (label != null) {
            viewButton.setMessage(label);
        }
    }

    private void setStatus(Text text, int color) {
        status = text;
        statusColor = color;
    }

    private boolean isDirty() {
        for (EditorTab tab : tabs) {
            if (tab.isDirty()) {
                return true;
            }
        }
        return false;
    }

    private ItemData collect() {
        ItemData data = source.data();
        for (EditorTab tab : tabs) {
            data = tab.merge(data);
        }
        return data;
    }

    private void save() {
        if (saving) {
            return;
        }
        for (EditorTab tab : tabs) {
            String error = tab.validate();
            if (error != null) {
                selectTab(tab);
                setStatus(Text.translatable(error), COLOR_ERROR);
                return;
            }
        }
        int mask = 0;
        for (EditorTab tab : tabs) {
            if (tab.isDirty()) {
                mask |= tab.tab().getMask();
            }
        }
        if (mask == 0) {
            leave();
            return;
        }
        SavePayload payload = new SavePayload(NBTManagerProtocol.PROTOCOL, source.slot(), source.fingerprint(),
                mask, collect(), source.data());
        int size = payload.encodedSize();
        if (size < 0 || size > NBTManagerProtocol.MAX_SAVE_BYTES) {
            setStatus(Text.translatable("nbtmanager.error.too_large"), COLOR_ERROR);
            return;
        }
        if (!ClientPlayNetworking.canSend(SavePayload.ID)) {
            setStatus(Text.translatable("nbtmanager.error.offline"), COLOR_ERROR);
            return;
        }
        ClientPlayNetworking.send(payload);
        saving = true;
        saveTimeoutTicks = SAVE_TIMEOUT_TICKS;
        saveButton.active = false;
        setStatus(Text.translatable("nbtmanager.status.saving"), COLOR_INFO);
    }

    // ---------- Preview ----------

    private void refreshPreview() {
        if (client == null) {
            return;
        }
        previewStack = ItemPreview.build(baseStack, collect(), client, this::resolveText, this::resolveLore);
        List<OrderedText> lines = new ArrayList<>();
        try {
            for (Text line : getTooltipFromItem(client, previewStack)) {
                List<OrderedText> wrapped = textRenderer.wrapLines(line, PREVIEW_WIDTH - 2 * PREVIEW_PADDING);
                // An empty line wraps to nothing, but it is a line of the tooltip all the same.
                if (wrapped.isEmpty()) {
                    lines.add(OrderedText.EMPTY);
                } else {
                    lines.addAll(wrapped);
                }
            }
        } catch (RuntimeException ex) {
            // The preview is cosmetic: log once and show an empty tooltip rather than closing the editor.
            if (!previewFailureLogged) {
                previewFailureLogged = true;
                LOGGER.warn("Could not build the preview tooltip", ex);
            }
        }
        previewLines = lines;
    }

    private Text resolveText(int kind, String text) {
        List<Text> rendered = previewCache.get(cacheKey(kind, text));
        return rendered != null ? rendered.get(0) : Text.literal(text);
    }

    private List<Text> resolveLore(List<String> lines) {
        List<Text> rendered = previewCache.get(cacheKey(ItemPreview.KIND_LORE_BLOCK, String.join(LINE_FEED, lines)));
        if (rendered != null) {
            return rendered;
        }
        List<Text> raw = new ArrayList<>(lines.size());
        for (String line : lines) {
            raw.add(Text.literal(line));
        }
        return raw;
    }

    private static String cacheKey(int kind, String text) {
        return kind + ":" + text;
    }

    private void requestPreview() {
        if (!ClientPlayNetworking.canSend(PreviewRequestPayload.ID)) {
            return;
        }
        ItemData draft = collect();
        List<PreviewRequestPayload.Entry> entries = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        addMissing(entries, seen, ItemPreview.KIND_CUSTOM_NAME, draft.lore().customName());
        addMissing(entries, seen, ItemPreview.KIND_ITEM_NAME, draft.general().itemName());
        if (!draft.lore().lines().isEmpty()) {
            addMissing(entries, seen, ItemPreview.KIND_LORE_BLOCK, String.join(LINE_FEED, draft.lore().lines()));
        }
        if (entries.isEmpty()) {
            return;
        }
        pendingRequestId = nextRequestId++;
        pendingEntries = List.copyOf(entries);
        ClientPlayNetworking.send(new PreviewRequestPayload(NBTManagerProtocol.PROTOCOL, pendingRequestId,
                pendingEntries));
    }

    private void addMissing(List<PreviewRequestPayload.Entry> entries, Set<String> seen, int kind,
                            @Nullable String text) {
        if (text == null || text.isEmpty() || text.length() > NBTManagerProtocol.MAX_PREVIEW_TEXT_CHARS
                || entries.size() >= MAX_PREVIEW_TEXTS) {
            return;
        }
        String key = cacheKey(kind, text);
        if (!previewCache.containsKey(key) && seen.add(key)) {
            entries.add(new PreviewRequestPayload.Entry(kind, text));
        }
    }

    /**
     * Parses the server's component JSON. A lore block is a JSON array with one component per lore line; any other
     * text is a single component. Returns an empty list when anything cannot be parsed, so that the caller falls
     * back to the raw text.
     */
    private List<Text> parseJson(String json, boolean loreBlock) {
        if (json.isEmpty() || client == null || client.world == null) {
            return List.of();
        }
        try {
            RegistryOps<JsonElement> ops = RegistryOps.of(JsonOps.INSTANCE, client.world.getRegistryManager());
            JsonElement root = JsonParser.parseString(json);
            if (!loreBlock || !root.isJsonArray()) {
                Text single = TextCodecs.CODEC.parse(ops, root).result().orElse(null);
                return single == null ? List.of() : List.of(single);
            }
            List<Text> lines = new ArrayList<>();
            for (JsonElement element : root.getAsJsonArray()) {
                Text line = TextCodecs.CODEC.parse(ops, element).result().orElse(null);
                if (line == null) {
                    return List.of();
                }
                lines.add(line);
            }
            return lines;
        } catch (RuntimeException ex) {
            // A component the client cannot parse (for example an unknown event) falls back to the raw text.
            return List.of();
        }
    }

    private void renderPreview(DrawContext context) {
        int top = HEADER_HEIGHT;
        context.drawItem(previewStack, previewLeft, top);
        context.drawStackOverlay(textRenderer, previewStack, previewLeft, top);
        int panelTop = top + PREVIEW_ICON_SIZE;
        int panelHeight = previewLines.size() * LINE_HEIGHT + 2 * PREVIEW_PADDING;
        context.fill(previewLeft, panelTop, previewLeft + PREVIEW_WIDTH, panelTop + panelHeight, COLOR_PANEL);
        int lineTop = panelTop + PREVIEW_PADDING;
        for (OrderedText line : previewLines) {
            context.drawTextWithShadow(textRenderer, line, previewLeft + PREVIEW_PADDING, lineTop, COLOR_TEXT);
            lineTop += LINE_HEIGHT;
        }
    }
}
