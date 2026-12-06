package net.dvmn2.nbtmanager.client.gui.tab;

import net.dvmn2.nbtmanager.client.gui.EditorScreen;
import net.dvmn2.nbtmanager.client.gui.RegistryIds;
import net.dvmn2.nbtmanager.client.network.ItemData;
import net.dvmn2.nbtmanager.client.network.ItemPayload;
import net.dvmn2.nbtmanager.client.network.NBTManagerProtocol;
import net.dvmn2.nbtmanager.client.network.Tab;
import net.dvmn2.nbtmanager.client.state.NBTManagerState;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** Edits enchantments, and stored enchantments on enchanted books. */
public final class EnchantmentsTab extends EditorTab {

    private static final int LEVEL_FIELD_WIDTH = 36;
    private static final int LEVEL_FIELD_LENGTH = 3;
    private static final int ROW_BUTTONS = 2;
    private static final int ADD_BUTTON_WIDTH = 140;
    private static final String PICKER_LABEL = "...";
    private static final String DEFAULT_ENCHANTMENT = "minecraft:sharpness";
    private static final String DEFAULT_LEVEL = "1";
    private static final Pattern DIGITS = Pattern.compile("\\d{0,3}");

    /** Mutable draft of one enchantment row. */
    private static final class Draft {
        private String key;
        private String level;

        private Draft(String key, String level) {
            this.key = key;
            this.level = level;
        }
    }

    private final boolean storedSupported;
    private final List<Draft> regular = new ArrayList<>();
    private final List<Draft> stored = new ArrayList<>();
    private boolean showStored;

    public EnchantmentsTab(EditorScreen screen, ItemPayload source, NBTManagerState.Hello hello) {
        super(screen, source, hello);
        ItemData.Enchants enchants = source.data().enchants();
        storedSupported = enchants.storedSupported();
        for (ItemData.EnchantEntry entry : enchants.enchantments()) {
            regular.add(new Draft(entry.key(), String.valueOf(entry.level())));
        }
        for (ItemData.EnchantEntry entry : enchants.stored()) {
            stored.add(new Draft(entry.key(), String.valueOf(entry.level())));
        }
    }

    @Override
    public Tab tab() {
        return Tab.ENCHANTMENTS;
    }

    @Override
    protected List<Row> rows() {
        List<Row> rows = new ArrayList<>();
        if (storedSupported) {
            rows.add(new Row(CONTROL_HEIGHT, rowTop -> button(left(), rowTop, contentWidth(), modeLabel(), () -> {
                showStored = !showStored;
                rebuild();
            })));
        }
        List<Draft> list = showStored ? stored : regular;
        for (Draft draft : list) {
            rows.add(entryRow(list, draft));
        }
        rows.add(new Row(CONTROL_HEIGHT, rowTop -> {
            ButtonWidget add = button(left(), rowTop, ADD_BUTTON_WIDTH,
                    Text.translatable("nbtmanager.button.add_enchantment"), () -> {
                        list.add(new Draft(DEFAULT_ENCHANTMENT, DEFAULT_LEVEL));
                        rebuildAtEnd();
                        screen.onChanged(false);
                    });
            add.active = list.size() < NBTManagerProtocol.MAX_ENTRIES;
        }));
        return rows;
    }

    @Override
    public ItemData merge(ItemData base) {
        ItemData.Enchants current = base.enchants();
        return base.withEnchants(new ItemData.Enchants(entries(regular), current.storedSupported(),
                current.storedSupported() ? entries(stored) : List.of()));
    }

    @Override
    public @Nullable String validate() {
        String error = validate(regular);
        return error != null ? error : validate(stored);
    }

    private Text modeLabel() {
        return Text.translatable(showStored ? "nbtmanager.enchantments.stored" : "nbtmanager.enchantments.regular");
    }

    private Row entryRow(List<Draft> list, Draft draft) {
        return new Row(CONTROL_HEIGHT, rowTop -> {
            int keyWidth = contentWidth() - ROW_BUTTONS * (SMALL_BUTTON + GAP) - LEVEL_FIELD_WIDTH - GAP;
            TextFieldWidget key = textField(left(), rowTop, keyWidth, draft.key, ID_LENGTH,
                    value -> draft.key = value);
            markKey(key, draft.key);
            key.setChangedListener(value -> {
                draft.key = value;
                markKey(key, value);
                screen.onChanged(false);
            });
            int next = left() + keyWidth + GAP;
            button(next, rowTop, SMALL_BUTTON, Text.literal(PICKER_LABEL), () -> pick(list, draft));
            TextFieldWidget level = textField(next + SMALL_BUTTON + GAP, rowTop, LEVEL_FIELD_WIDTH, draft.level,
                    LEVEL_FIELD_LENGTH, value -> {
                        draft.level = value;
                        screen.onChanged(false);
                    });
            level.setTextPredicate(text -> DIGITS.matcher(text).matches());
            button(next + SMALL_BUTTON + GAP + LEVEL_FIELD_WIDTH + GAP, rowTop, SMALL_BUTTON, Text.literal("X"),
                    () -> {
                        list.remove(draft);
                        rebuild();
                        screen.onChanged(false);
                    });
        });
    }

    /** Opens the enchantment picker for {@code draft}; the other rows of {@code list} are marked as used. */
    private void pick(List<Draft> list, Draft draft) {
        Set<Identifier> used = new HashSet<>();
        for (Draft other : list) {
            Identifier id = RegistryIds.parse(other.key);
            if (other != draft && id != null) {
                used.add(id);
            }
        }
        screen.openPicker(Text.translatable("nbtmanager.picker.enchantment"), RegistryIds.enchantmentChoices(), used,
                id -> {
                    draft.key = id.toString();
                    screen.onChanged(false);
                });
    }

    private static void markKey(TextFieldWidget field, String key) {
        Identifier id = RegistryIds.parse(key);
        markValid(field, id != null && RegistryIds.hasEnchantment(id));
    }

    private static List<ItemData.EnchantEntry> entries(List<Draft> drafts) {
        List<ItemData.EnchantEntry> entries = new ArrayList<>(drafts.size());
        for (Draft draft : drafts) {
            entries.add(new ItemData.EnchantEntry(normalizeId(draft.key), parseInt(draft.level, 0)));
        }
        return List.copyOf(entries);
    }

    private @Nullable String validate(List<Draft> drafts) {
        Set<String> seen = new HashSet<>();
        for (Draft draft : drafts) {
            Identifier id = RegistryIds.parse(draft.key);
            if (id == null || !RegistryIds.hasEnchantment(id)) {
                return ERROR_ID;
            }
            Integer level = parseIntOrNull(draft.level);
            if (level == null || level < 1 || level > hello.maxEnchantLevel()) {
                return ERROR_NUMBER;
            }
            if (!seen.add(id.toString())) {
                return ERROR_DUPLICATE;
            }
        }
        return null;
    }
}
