package net.dvmn2.nbtmanager.client.gui.tab;

import net.dvmn2.nbtmanager.client.gui.ColorPickerScreen;
import net.dvmn2.nbtmanager.client.gui.EditorScreen;
import net.dvmn2.nbtmanager.client.gui.RegistryIds;
import net.dvmn2.nbtmanager.client.network.ItemData;
import net.dvmn2.nbtmanager.client.network.ItemPayload;
import net.dvmn2.nbtmanager.client.network.NBTManagerProtocol;
import net.dvmn2.nbtmanager.client.network.Tab;
import net.dvmn2.nbtmanager.client.state.NBTManagerState;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Item name, amount, durability, glint, rarity, item model and custom model data. */
public final class GeneralTab extends EditorTab {

    private static final List<String> RARITIES = List.of("", "common", "uncommon", "rare", "epic");
    private static final int GLINT_MODES = 3;
    private static final int MIN_STACK_SIZE = 1;
    private static final int MAX_STACK_SIZE = 99;
    private static final int NUMBER_FIELD_WIDTH = 70;
    private static final int NUMBER_FIELD_LENGTH = 9;
    private static final int MAX_REPAIR_COST = 1_000_000;
    private static final int MAX_RGB = 0xFFFFFF;
    private static final int HEX_FIELD_LENGTH = 7;
    private static final int HEX_RADIX = 16;
    private static final String HEX_PREFIX = "#";
    private static final String PICKER_LABEL = "...";
    private static final String LIST_SEPARATOR = ",";
    private static final Pattern DIGITS = Pattern.compile("\\d{0,9}");
    private static final Pattern HEX = Pattern.compile("#?[0-9a-fA-F]{0,6}");

    private final ItemData.General original;
    private String itemName;
    private String amount;
    private String maxStack;
    private String damage;
    private String maxDamage;
    private boolean unbreakable;
    private int glint;
    private int rarity;
    private String itemModel;
    private String floats;
    private String flags;
    private String strings;
    private String repairCost;
    private String color;
    private String trimMaterial;
    private String trimPattern;

    public GeneralTab(EditorScreen screen, ItemPayload source, NBTManagerState.Hello hello) {
        super(screen, source, hello);
        original = source.data().general();
        itemName = original.itemName() == null ? "" : original.itemName();
        amount = String.valueOf(original.amount());
        maxStack = original.maxStackSize() == null ? "" : String.valueOf(original.maxStackSize());
        damage = String.valueOf(original.damage());
        maxDamage = original.maxDamage() == null ? "" : String.valueOf(original.maxDamage());
        unbreakable = original.unbreakable();
        glint = Math.max(0, Math.min(GLINT_MODES - 1, original.glint()));
        rarity = Math.max(0, RARITIES.indexOf(original.rarity()));
        itemModel = original.itemModel();
        ItemData.ModelData model = original.modelData();
        floats = model == null ? "" : join(model.floats());
        flags = model == null ? "" : join(model.flags());
        strings = model == null ? "" : String.join(LIST_SEPARATOR, model.strings());
        repairCost = String.valueOf(original.repairCost());
        color = original.color() != null && original.color().present() ? hex(original.color().rgb()) : "";
        trimMaterial = original.trim() == null ? "" : original.trim().material();
        trimPattern = original.trim() == null ? "" : original.trim().pattern();
    }

    @Override
    public Tab tab() {
        return Tab.GENERAL;
    }

    @Override
    protected List<Row> rows() {
        int textLength = hello.maxTextLength();
        List<Row> rows = new ArrayList<>();
        rows.add(textRow(Text.translatable("nbtmanager.general.item_name"), itemName, textLength, null, 0,
                value -> itemName = value, true));
        rows.add(textRow(Text.translatable("nbtmanager.general.amount"), amount, NUMBER_FIELD_LENGTH,
                text -> DIGITS.matcher(text).matches(), NUMBER_FIELD_WIDTH, value -> amount = value, false));
        rows.add(textRow(Text.translatable("nbtmanager.general.max_stack_size"), maxStack, NUMBER_FIELD_LENGTH,
                text -> DIGITS.matcher(text).matches(), NUMBER_FIELD_WIDTH, value -> maxStack = value, false));
        if (original.damageable()) {
            rows.add(textRow(Text.translatable("nbtmanager.general.damage"), damage, NUMBER_FIELD_LENGTH,
                    text -> DIGITS.matcher(text).matches(), NUMBER_FIELD_WIDTH, value -> damage = value, false));
            rows.add(textRow(Text.translatable("nbtmanager.general.max_damage"), maxDamage, NUMBER_FIELD_LENGTH,
                    text -> DIGITS.matcher(text).matches(), NUMBER_FIELD_WIDTH, value -> maxDamage = value, false));
        }
        rows.add(toggleRow(Text.translatable("nbtmanager.general.unbreakable"), () -> unbreakable,
                value -> unbreakable = value));
        rows.add(cycleRow(Text.translatable("nbtmanager.general.glint"), () -> glint, value -> glint = value,
                GLINT_MODES, value -> Text.translatable("nbtmanager.glint." + value)));
        rows.add(cycleRow(Text.translatable("nbtmanager.general.rarity"), () -> rarity, value -> rarity = value,
                RARITIES.size(), value -> Text.translatable("nbtmanager.rarity."
                        + (value == 0 ? "default" : RARITIES.get(value)))));
        rows.add(textRow(Text.translatable("nbtmanager.general.item_model"), itemModel, ID_LENGTH, null, 0,
                value -> itemModel = value, false));
        rows.add(textRow(Text.translatable("nbtmanager.general.model_floats"), floats, ID_LENGTH, null, 0,
                value -> floats = value, false));
        rows.add(textRow(Text.translatable("nbtmanager.general.model_flags"), flags, ID_LENGTH, null, 0,
                value -> flags = value, false));
        rows.add(textRow(Text.translatable("nbtmanager.general.model_strings"), strings, ID_LENGTH, null, 0,
                value -> strings = value, false));
        rows.add(textRow(Text.translatable("nbtmanager.general.repair_cost"), repairCost, NUMBER_FIELD_LENGTH,
                text -> DIGITS.matcher(text).matches(), NUMBER_FIELD_WIDTH, value -> repairCost = value, false));
        if (original.color() != null) {
            rows.add(colorRow());
        }
        if (original.trim() != null) {
            rows.add(keyRow(Text.translatable("nbtmanager.general.trim_material"), trimMaterial,
                    value -> trimMaterial = value, RegistryIds::trimMaterialChoices,
                    Text.translatable("nbtmanager.picker.trim_material")));
            rows.add(keyRow(Text.translatable("nbtmanager.general.trim_pattern"), trimPattern,
                    value -> trimPattern = value, RegistryIds::trimPatternChoices,
                    Text.translatable("nbtmanager.picker.trim_pattern")));
        }
        return rows;
    }

    /** The dye color as hex text with a button that opens the color picker; an empty field removes the dye. */
    private Row colorRow() {
        return new Row(CONTROL_HEIGHT, rowTop -> {
            label(left(), rowTop, Text.translatable("nbtmanager.general.color"));
            TextFieldWidget field = textField(left() + LABEL_WIDTH, rowTop, NUMBER_FIELD_WIDTH, color,
                    HEX_FIELD_LENGTH, value -> {
                        color = value;
                        screen.onChanged(false);
                    });
            field.setTextPredicate(text -> HEX.matcher(text).matches());
            button(left() + LABEL_WIDTH + NUMBER_FIELD_WIDTH + GAP, rowTop, SMALL_BUTTON,
                    Text.literal(PICKER_LABEL), () -> screen.open(parent ->
                            new ColorPickerScreen(parent, result -> {
                                color = hex(result.rgb());
                                screen.onChanged(false);
                            })));
        });
    }

    @Override
    public ItemData merge(ItemData base) {
        ItemData.General general = base.general();
        boolean durable = general.damageable();
        ItemData.General merged = new ItemData.General(
                blankToNull(itemName),
                parseInt(amount, general.amount()),
                parseOptionalInt(maxStack, general.maxStackSize()),
                durable,
                durable ? parseInt(damage, general.damage()) : general.damage(),
                durable ? parseOptionalInt(maxDamage, general.maxDamage()) : general.maxDamage(),
                unbreakable,
                glint,
                RARITIES.get(rarity),
                itemModel.isBlank() ? "" : normalizeId(itemModel),
                mergeModelData(general.modelData()),
                parseInt(repairCost, general.repairCost()),
                mergeColor(general.color()),
                mergeTrim(general.trim()));
        return base.withGeneral(merged);
    }

    private ItemData.@Nullable ColorEntry mergeColor(ItemData.@Nullable ColorEntry fallback) {
        if (fallback == null) {
            return null;
        }
        if (color.isBlank()) {
            return new ItemData.ColorEntry(false, 0);
        }
        Integer rgb = parseHex(color);
        return rgb == null ? fallback : new ItemData.ColorEntry(true, rgb);
    }

    private ItemData.@Nullable TrimEntry mergeTrim(ItemData.@Nullable TrimEntry fallback) {
        if (fallback == null) {
            return null;
        }
        if (trimMaterial.isBlank() && trimPattern.isBlank()) {
            return new ItemData.TrimEntry(false, "", "");
        }
        return new ItemData.TrimEntry(true, idOrEmpty(trimMaterial), idOrEmpty(trimPattern));
    }

    @Override
    public @Nullable String validate() {
        Integer amountValue = parseIntOrNull(amount);
        if (amountValue == null || amountValue < MIN_STACK_SIZE || amountValue > MAX_STACK_SIZE) {
            return ERROR_NUMBER;
        }
        Integer stackValue = parseOptionalInt(maxStack, -1);
        if (stackValue != null && (stackValue < MIN_STACK_SIZE || stackValue > MAX_STACK_SIZE)) {
            return ERROR_NUMBER;
        }
        if (original.damageable()) {
            Integer damageValue = parseIntOrNull(damage);
            Integer maxDamageValue = parseOptionalInt(maxDamage, -1);
            if (damageValue == null || damageValue < 0 || (maxDamageValue != null && maxDamageValue < 1)) {
                return ERROR_NUMBER;
            }
        }
        if (!itemModel.isBlank() && Identifier.tryParse(itemModel.trim()) == null) {
            return ERROR_ID;
        }
        String error = validateExtras();
        if (error != null) {
            return error;
        }
        return parseModelData() == null && hasModelDataText() ? ERROR_LIST : null;
    }

    /** Checks the repair cost, the dye color and the armor trim. */
    private @Nullable String validateExtras() {
        Integer cost = parseIntOrNull(repairCost);
        if (cost == null || cost < 0 || cost > MAX_REPAIR_COST) {
            return ERROR_NUMBER;
        }
        if (!color.isBlank() && parseHex(color) == null) {
            return ERROR_NUMBER;
        }
        boolean trimEmpty = trimMaterial.isBlank() && trimPattern.isBlank();
        boolean trimValid = !trimMaterial.isBlank() && !trimPattern.isBlank()
                && isIdOrBlank(trimMaterial) && isIdOrBlank(trimPattern);
        return original.trim() != null && !trimEmpty && !trimValid ? ERROR_ID : null;
    }

    private static @Nullable Integer parseHex(String text) {
        String digits = text.trim();
        if (digits.startsWith(HEX_PREFIX)) {
            digits = digits.substring(HEX_PREFIX.length());
        }
        try {
            int value = Integer.parseInt(digits, HEX_RADIX);
            return value < 0 || value > MAX_RGB ? null : value;
        } catch (NumberFormatException ex) {
            // Not a hex number: the caller reports it or keeps the original color.
            return null;
        }
    }

    private static String hex(int rgb) {
        return String.format(Locale.ROOT, "%06x", rgb);
    }

    private boolean hasModelDataText() {
        return !floats.isBlank() || !flags.isBlank() || !strings.isBlank();
    }

    private ItemData.@Nullable ModelData mergeModelData(ItemData.@Nullable ModelData fallback) {
        if (!hasModelDataText()) {
            return null;
        }
        ItemData.ModelData parsed = parseModelData();
        return parsed == null ? fallback : parsed;
    }

    /** Returns the model data, or null when the text is empty or malformed. */
    private ItemData.@Nullable ModelData parseModelData() {
        try {
            List<Float> floatValues = new ArrayList<>();
            for (String part : split(floats)) {
                floatValues.add(Float.parseFloat(part));
            }
            List<Boolean> flagValues = new ArrayList<>();
            for (String part : split(flags)) {
                flagValues.add(parseBoolean(part));
            }
            List<String> stringValues = split(strings);
            int limit = NBTManagerProtocol.MAX_MODEL_VALUES;
            if (floatValues.size() > limit || flagValues.size() > limit || stringValues.size() > limit
                    || floatValues.stream().anyMatch(value -> !Float.isFinite(value))) {
                return null;
            }
            if (floatValues.isEmpty() && flagValues.isEmpty() && stringValues.isEmpty()) {
                return null;
            }
            return new ItemData.ModelData(List.copyOf(floatValues), List.copyOf(flagValues),
                    List.copyOf(stringValues));
        } catch (NumberFormatException ex) {
            // Malformed lists are reported by validate(); merging keeps the original values.
            return null;
        }
    }

    private static boolean parseBoolean(String text) {
        if ("true".equalsIgnoreCase(text)) {
            return true;
        }
        if ("false".equalsIgnoreCase(text)) {
            return false;
        }
        throw new NumberFormatException("Not a boolean: " + text);
    }

    private static List<String> split(String text) {
        List<String> parts = new ArrayList<>();
        if (text.isBlank()) {
            return parts;
        }
        for (String part : text.split(LIST_SEPARATOR, -1)) {
            parts.add(part.trim());
        }
        return parts;
    }

    private static String join(List<?> values) {
        List<String> parts = new ArrayList<>(values.size());
        for (Object value : values) {
            parts.add(String.valueOf(value));
        }
        return String.join(LIST_SEPARATOR, parts);
    }
}
