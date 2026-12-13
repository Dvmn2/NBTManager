package net.dvmn2.nbtmanager.client.network;

import net.minecraft.network.PacketByteBuf;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Editable state of an item, one section per editor tab; the wire format is described in
 * {@link ItemPayload}, {@link SavePayload}, {@link SpecialCodec} and {@link ComponentCodec}.
 *
 * @param general    general properties
 * @param lore       custom name and lore lines
 * @param enchants   enchantments
 * @param attributes explicit attribute modifiers
 * @param tooltip    tooltip visibility
 * @param data       persistent data entries
 * @param special    properties of special item types
 * @param equipment  the equippable component
 * @param food       the food, consumable and use remainder components
 * @param weapon     the kinetic and piercing weapon components
 * @param material   the item type and the types it can be changed to
 */
public record ItemData(
        General general,
        Lore lore,
        Enchants enchants,
        List<AttributeEntry> attributes,
        Tooltip tooltip,
        List<DataEntry> data,
        SpecialData special,
        EquipmentData equipment,
        FoodData food,
        WeaponData weapon,
        MaterialData material) {

    /**
     * General item properties.
     *
     * @param itemName     item name in MiniMessage, or null when absent
     * @param amount       stack size
     * @param maxStackSize explicit maximum stack size, or null for the item default
     * @param damageable   whether the durability fields are meaningful
     * @param damage       current damage
     * @param maxDamage    explicit maximum damage, or null for the item default
     * @param unbreakable  whether the item is unbreakable
     * @param glint        glint override: 0 default, 1 on, 2 off
     * @param rarity       lowercase rarity name, empty for the item default
     * @param itemModel    item model key, empty for the item default
     * @param modelData    custom model data values, or null when absent
     * @param repairCost   anvil repair cost
     * @param color        dye color, or null when the item cannot be dyed
     * @param trim         armor trim, or null when the item cannot have one
     */
    public record General(
            @Nullable String itemName,
            int amount,
            @Nullable Integer maxStackSize,
            boolean damageable,
            int damage,
            @Nullable Integer maxDamage,
            boolean unbreakable,
            int glint,
            String rarity,
            String itemModel,
            @Nullable ModelData modelData,
            int repairCost,
            @Nullable ColorEntry color,
            @Nullable TrimEntry trim) {
    }

    /**
     * Dye color of leather armor or a potion.
     *
     * @param present whether the item has a color of its own
     * @param rgb     the color, meaningful only when present
     */
    public record ColorEntry(boolean present, int rgb) {
    }

    /**
     * Armor trim.
     *
     * @param present  whether the item is trimmed
     * @param material trim material key, empty when not present
     * @param pattern  trim pattern key, empty when not present
     */
    public record TrimEntry(boolean present, String material, String pattern) {
    }

    /**
     * Content of the Lore tab.
     *
     * @param customName custom name in MiniMessage, or null when absent
     * @param lines      lore lines in MiniMessage
     */
    public record Lore(@Nullable String customName, List<String> lines) {
    }

    /** Custom model data values. */
    public record ModelData(List<Float> floats, List<Boolean> flags, List<String> strings) {
    }

    /** Enchantments; {@code stored} is empty unless {@code storedSupported}. */
    public record Enchants(List<EnchantEntry> enchantments, boolean storedSupported, List<EnchantEntry> stored) {
    }

    /** One enchantment: namespaced key and level. */
    public record EnchantEntry(String key, int level) {
    }

    /**
     * One attribute modifier.
     *
     * @param attribute attribute key
     * @param id        modifier key
     * @param amount    modifier amount
     * @param operation 0 add value, 1 add multiplied base, 2 add multiplied total
     * @param slot      slot group name
     */
    public record AttributeEntry(String attribute, String id, double amount, int operation, String slot) {
    }

    /**
     * Tooltip visibility and style: whole tooltip, the enabled {@code ItemFlag} names and the style key (empty
     * for the default style).
     */
    public record Tooltip(boolean hideTooltip, List<String> flags, String style) {
    }

    /**
     * One persistent data entry.
     *
     * @param key   namespaced key
     * @param type  0 string, 1 int, 2 long, 3 double, 4 float, 5 short, 6 byte
     * @param value value as text
     */
    public record DataEntry(String key, int type, String value) {
    }

    /** Returns an item with every section empty; used as the placeholder of ignored messages. */
    public static ItemData empty() {
        return new ItemData(
                new General(null, 1, null, false, 0, null, false, 0, "", "", null, 0, null, null),
                new Lore(null, List.of()),
                new Enchants(List.of(), false, List.of()),
                List.of(),
                new Tooltip(false, List.of(), ""),
                List.of(),
                new SpecialData(null, null, null, null, null, null, null, null, null, null, null),
                new EquipmentData(ComponentMode.DEFAULT, "head", "", "", "", null, true, true, true, false, false,
                        ""),
                new FoodData(new FoodData.Food(ComponentMode.DEFAULT, 0, 0f, false),
                        new FoodData.Consumable(ComponentMode.DEFAULT, 1.6f, "eat", "", true, List.of()),
                        new FoodData.Remainder(ComponentMode.DEFAULT, null, -1, 0L)),
                new WeaponData(
                        new WeaponData.Kinetic(ComponentMode.DEFAULT, 0, 10, 1f, 0f, "", "", null, null, null),
                        new WeaponData.Piercing(ComponentMode.DEFAULT, false, false, "", "")),
                new MaterialData("", List.of()));
    }

    public ItemData withGeneral(General value) {
        return new ItemData(value, lore, enchants, attributes, tooltip, data, special, equipment, food, weapon,
                material);
    }

    public ItemData withLore(Lore value) {
        return new ItemData(general, value, enchants, attributes, tooltip, data, special, equipment, food, weapon,
                material);
    }

    public ItemData withEnchants(Enchants value) {
        return new ItemData(general, lore, value, attributes, tooltip, data, special, equipment, food, weapon,
                material);
    }

    public ItemData withAttributes(List<AttributeEntry> value) {
        return new ItemData(general, lore, enchants, value, tooltip, data, special, equipment, food, weapon, material);
    }

    public ItemData withTooltip(Tooltip value) {
        return new ItemData(general, lore, enchants, attributes, value, data, special, equipment, food, weapon,
                material);
    }

    public ItemData withData(List<DataEntry> value) {
        return new ItemData(general, lore, enchants, attributes, tooltip, value, special, equipment, food, weapon,
                material);
    }

    public ItemData withSpecial(SpecialData value) {
        return new ItemData(general, lore, enchants, attributes, tooltip, data, value, equipment, food, weapon,
                material);
    }

    public ItemData withEquipment(EquipmentData value) {
        return new ItemData(general, lore, enchants, attributes, tooltip, data, special, value, food, weapon, material);
    }

    public ItemData withFood(FoodData value) {
        return new ItemData(general, lore, enchants, attributes, tooltip, data, special, equipment, value, weapon,
                material);
    }

    public ItemData withWeapon(WeaponData value) {
        return new ItemData(general, lore, enchants, attributes, tooltip, data, special, equipment, food, value,
                material);
    }

    public ItemData withMaterial(MaterialData value) {
        return new ItemData(general, lore, enchants, attributes, tooltip, data, special, equipment, food, weapon,
                value);
    }

    // ---------- Decoding (S2C item) ----------

    /** Reads all eleven sections of an item snapshot. */
    public static ItemData read(PacketByteBuf buf) {
        General general = readGeneral(buf);
        Lore lore = readLore(buf);
        Enchants enchants = readEnchants(buf);
        List<AttributeEntry> attributes = readAttributes(buf);
        boolean hideTooltip = buf.readBoolean();
        List<String> flags = readStrings(buf, NBTManagerProtocol.MAX_FLAGS, NBTManagerProtocol.MAX_ID_BYTES);
        Tooltip tooltip = new Tooltip(hideTooltip, flags, buf.readString(NBTManagerProtocol.MAX_ID_BYTES));
        List<DataEntry> data = readDataEntries(buf);
        SpecialData special = SpecialCodec.read(buf);
        EquipmentData equipment = ComponentCodec.readEquipment(buf);
        FoodData food = ComponentCodec.readFood(buf);
        WeaponData weapon = ComponentCodec.readWeapon(buf);
        MaterialData material = readMaterial(buf);
        return new ItemData(general, lore, enchants, attributes, tooltip, data, special, equipment, food, weapon,
                material);
    }

    /** Reads a list of strings with explicit limits. */
    public static List<String> readStrings(PacketByteBuf buf, int maxCount, int maxBytes) {
        int count = NBTManagerProtocol.readCount(buf, maxCount);
        List<String> values = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            values.add(buf.readString(maxBytes));
        }
        return List.copyOf(values);
    }

    private static MaterialData readMaterial(PacketByteBuf buf) {
        String material = buf.readString(NBTManagerProtocol.MAX_ID_BYTES);
        return new MaterialData(material, readStrings(buf, NBTManagerProtocol.MAX_MATERIAL_OPTIONS,
                NBTManagerProtocol.MAX_ID_BYTES));
    }

    private static General readGeneral(PacketByteBuf buf) {
        String itemName = buf.readBoolean() ? buf.readString(NBTManagerProtocol.MAX_TEXT_BYTES) : null;
        int amount = buf.readVarInt();
        Integer maxStackSize = buf.readBoolean() ? buf.readVarInt() : null;
        boolean damageable = buf.readBoolean();
        int damage = 0;
        Integer maxDamage = null;
        if (damageable) {
            damage = buf.readVarInt();
            maxDamage = buf.readBoolean() ? buf.readVarInt() : null;
        }
        boolean unbreakable = buf.readBoolean();
        int glint = buf.readVarInt();
        String rarity = buf.readString(NBTManagerProtocol.MAX_ID_BYTES);
        String itemModel = buf.readString(NBTManagerProtocol.MAX_ID_BYTES);
        ModelData modelData = buf.readBoolean() ? readModelData(buf) : null;
        int repairCost = buf.readVarInt();
        ColorEntry color = readColor(buf);
        TrimEntry trim = readTrim(buf);
        return new General(itemName, amount, maxStackSize, damageable, damage, maxDamage,
                unbreakable, glint, rarity, itemModel, modelData, repairCost, color, trim);
    }

    private static @Nullable ColorEntry readColor(PacketByteBuf buf) {
        if (!buf.readBoolean()) {
            return null;
        }
        return buf.readBoolean() ? new ColorEntry(true, buf.readVarInt()) : new ColorEntry(false, 0);
    }

    private static @Nullable TrimEntry readTrim(PacketByteBuf buf) {
        if (!buf.readBoolean()) {
            return null;
        }
        if (!buf.readBoolean()) {
            return new TrimEntry(false, "", "");
        }
        String material = buf.readString(NBTManagerProtocol.MAX_ID_BYTES);
        return new TrimEntry(true, material, buf.readString(NBTManagerProtocol.MAX_ID_BYTES));
    }

    private static Lore readLore(PacketByteBuf buf) {
        String customName = buf.readBoolean() ? buf.readString(NBTManagerProtocol.MAX_TEXT_BYTES) : null;
        return new Lore(customName,
                readStrings(buf, NBTManagerProtocol.MAX_LORE_LINES, NBTManagerProtocol.MAX_TEXT_BYTES));
    }

    private static ModelData readModelData(PacketByteBuf buf) {
        int floatCount = NBTManagerProtocol.readCount(buf, NBTManagerProtocol.MAX_MODEL_VALUES);
        List<Float> floats = new ArrayList<>(floatCount);
        for (int i = 0; i < floatCount; i++) {
            floats.add(buf.readFloat());
        }
        int flagCount = NBTManagerProtocol.readCount(buf, NBTManagerProtocol.MAX_MODEL_VALUES);
        List<Boolean> flags = new ArrayList<>(flagCount);
        for (int i = 0; i < flagCount; i++) {
            flags.add(buf.readBoolean());
        }
        List<String> strings = readStrings(buf, NBTManagerProtocol.MAX_MODEL_VALUES, NBTManagerProtocol.MAX_ID_BYTES);
        return new ModelData(List.copyOf(floats), List.copyOf(flags), strings);
    }

    private static Enchants readEnchants(PacketByteBuf buf) {
        List<EnchantEntry> enchantments = readEnchantList(buf);
        boolean storedSupported = buf.readBoolean();
        List<EnchantEntry> stored = storedSupported ? readEnchantList(buf) : List.of();
        return new Enchants(enchantments, storedSupported, stored);
    }

    private static List<EnchantEntry> readEnchantList(PacketByteBuf buf) {
        int count = NBTManagerProtocol.readCount(buf, NBTManagerProtocol.MAX_ENTRIES);
        List<EnchantEntry> entries = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            String key = buf.readString(NBTManagerProtocol.MAX_ID_BYTES);
            entries.add(new EnchantEntry(key, buf.readVarInt()));
        }
        return List.copyOf(entries);
    }

    private static List<AttributeEntry> readAttributes(PacketByteBuf buf) {
        int count = NBTManagerProtocol.readCount(buf, NBTManagerProtocol.MAX_ENTRIES);
        List<AttributeEntry> entries = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            String attribute = buf.readString(NBTManagerProtocol.MAX_ID_BYTES);
            String id = buf.readString(NBTManagerProtocol.MAX_ID_BYTES);
            double amount = buf.readDouble();
            int operation = buf.readVarInt();
            String slot = buf.readString(NBTManagerProtocol.MAX_ID_BYTES);
            entries.add(new AttributeEntry(attribute, id, Double.isFinite(amount) ? amount : 0.0, operation, slot));
        }
        return List.copyOf(entries);
    }

    private static List<DataEntry> readDataEntries(PacketByteBuf buf) {
        int count = NBTManagerProtocol.readCount(buf, NBTManagerProtocol.MAX_ENTRIES);
        List<DataEntry> entries = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            String key = buf.readString(NBTManagerProtocol.MAX_ID_BYTES);
            int type = buf.readVarInt();
            entries.add(new DataEntry(key, type, buf.readString(NBTManagerProtocol.MAX_VALUE_BYTES)));
        }
        return List.copyOf(entries);
    }

    // ---------- Encoding (C2S save) ----------

    /**
     * Writes the sections selected by the mask.
     *
     * @param buf      target buffer
     * @param mask     tab bits of the sections to write
     * @param original the snapshot the editor was opened on; used to find removed persistent data keys
     */
    public void write(PacketByteBuf buf, int mask, ItemData original) {
        if (Tab.GENERAL.isIn(mask)) {
            writeGeneral(buf);
        }
        if (Tab.LORE.isIn(mask)) {
            writeLore(buf);
        }
        if (Tab.ENCHANTMENTS.isIn(mask)) {
            writeEnchants(buf);
        }
        if (Tab.ATTRIBUTES.isIn(mask)) {
            writeAttributes(buf);
        }
        if (Tab.TOOLTIP.isIn(mask)) {
            buf.writeBoolean(tooltip.hideTooltip());
            writeStrings(buf, tooltip.flags(), NBTManagerProtocol.MAX_FLAGS);
            buf.writeString(tooltip.style());
        }
        if (Tab.DATA.isIn(mask)) {
            writeData(buf, original);
        }
        if (Tab.SPECIAL.isIn(mask)) {
            SpecialCodec.write(buf, special);
        }
        if (Tab.EQUIPMENT.isIn(mask)) {
            ComponentCodec.writeEquipment(buf, equipment);
        }
        if (Tab.FOOD.isIn(mask)) {
            ComponentCodec.writeFood(buf, food);
        }
        if (Tab.WEAPON.isIn(mask)) {
            ComponentCodec.writeWeapon(buf, weapon);
        }
        if (Tab.MATERIAL.isIn(mask)) {
            // The options are the server's to list; a save carries none, as the shared format allows.
            buf.writeString(material.material(), NBTManagerProtocol.MAX_ID_BYTES);
            writeStrings(buf, List.of(), NBTManagerProtocol.MAX_MATERIAL_OPTIONS);
        }
    }

    private void writeGeneral(PacketByteBuf buf) {
        writeOptionalString(buf, general.itemName());
        buf.writeVarInt(general.amount());
        buf.writeBoolean(general.maxStackSize() != null);
        if (general.maxStackSize() != null) {
            buf.writeVarInt(general.maxStackSize());
        }
        buf.writeBoolean(general.damageable());
        if (general.damageable()) {
            buf.writeVarInt(general.damage());
            buf.writeBoolean(general.maxDamage() != null);
            if (general.maxDamage() != null) {
                buf.writeVarInt(general.maxDamage());
            }
        }
        buf.writeBoolean(general.unbreakable());
        buf.writeVarInt(general.glint());
        buf.writeString(general.rarity());
        buf.writeString(general.itemModel());
        writeModelData(buf, general.modelData());
        buf.writeVarInt(general.repairCost());
        writeColor(buf, general.color());
        writeTrim(buf, general.trim());
    }

    private static void writeColor(PacketByteBuf buf, @Nullable ColorEntry color) {
        buf.writeBoolean(color != null);
        if (color != null) {
            buf.writeBoolean(color.present());
            if (color.present()) {
                buf.writeVarInt(color.rgb());
            }
        }
    }

    private static void writeTrim(PacketByteBuf buf, @Nullable TrimEntry trim) {
        buf.writeBoolean(trim != null);
        if (trim != null) {
            buf.writeBoolean(trim.present());
            if (trim.present()) {
                buf.writeString(trim.material());
                buf.writeString(trim.pattern());
            }
        }
    }

    private void writeLore(PacketByteBuf buf) {
        writeOptionalString(buf, lore.customName());
        writeStrings(buf, lore.lines(), NBTManagerProtocol.MAX_LORE_LINES);
    }

    private static void writeModelData(PacketByteBuf buf, @Nullable ModelData model) {
        buf.writeBoolean(model != null);
        if (model == null) {
            return;
        }
        NBTManagerProtocol.writeCount(buf, model.floats().size(), NBTManagerProtocol.MAX_MODEL_VALUES);
        for (float value : model.floats()) {
            buf.writeFloat(value);
        }
        NBTManagerProtocol.writeCount(buf, model.flags().size(), NBTManagerProtocol.MAX_MODEL_VALUES);
        for (boolean value : model.flags()) {
            buf.writeBoolean(value);
        }
        writeStrings(buf, model.strings(), NBTManagerProtocol.MAX_MODEL_VALUES);
    }

    private void writeEnchants(PacketByteBuf buf) {
        writeEnchantList(buf, enchants.enchantments());
        buf.writeBoolean(enchants.storedSupported());
        if (enchants.storedSupported()) {
            writeEnchantList(buf, enchants.stored());
        }
    }

    private static void writeEnchantList(PacketByteBuf buf, List<EnchantEntry> entries) {
        NBTManagerProtocol.writeCount(buf, entries.size(), NBTManagerProtocol.MAX_ENTRIES);
        for (EnchantEntry entry : entries) {
            buf.writeString(entry.key());
            buf.writeVarInt(entry.level());
        }
    }

    private void writeAttributes(PacketByteBuf buf) {
        NBTManagerProtocol.writeCount(buf, attributes.size(), NBTManagerProtocol.MAX_ENTRIES);
        for (AttributeEntry entry : attributes) {
            buf.writeString(entry.attribute());
            buf.writeString(entry.id());
            buf.writeDouble(entry.amount());
            buf.writeVarInt(entry.operation());
            buf.writeString(entry.slot());
        }
    }

    /** Writes only the entries that are new or changed, then the keys that the editor deleted. */
    private void writeData(PacketByteBuf buf, ItemData original) {
        Set<DataEntry> originalEntries = new HashSet<>(original.data());
        List<DataEntry> changed = new ArrayList<>();
        Set<String> keptKeys = new HashSet<>();
        for (DataEntry entry : data) {
            keptKeys.add(entry.key());
            if (!originalEntries.contains(entry)) {
                changed.add(entry);
            }
        }
        List<String> removed = new ArrayList<>();
        for (DataEntry entry : original.data()) {
            if (!keptKeys.contains(entry.key())) {
                removed.add(entry.key());
            }
        }
        NBTManagerProtocol.writeCount(buf, changed.size(), NBTManagerProtocol.MAX_ENTRIES);
        for (DataEntry entry : changed) {
            buf.writeString(entry.key());
            buf.writeVarInt(entry.type());
            buf.writeString(entry.value());
        }
        writeStrings(buf, removed, NBTManagerProtocol.MAX_ENTRIES);
    }

    private static void writeOptionalString(PacketByteBuf buf, @Nullable String value) {
        buf.writeBoolean(value != null);
        if (value != null) {
            buf.writeString(value);
        }
    }

    private static void writeStrings(PacketByteBuf buf, List<String> values, int maxCount) {
        NBTManagerProtocol.writeCount(buf, values.size(), maxCount);
        for (String value : values) {
            buf.writeString(value);
        }
    }
}
