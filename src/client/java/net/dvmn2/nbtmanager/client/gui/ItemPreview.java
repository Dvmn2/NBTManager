package net.dvmn2.nbtmanager.client.gui;

import net.dvmn2.nbtmanager.client.network.ItemData;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.ComponentType;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.DyedColorComponent;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.equipment.trim.ArmorTrim;
import net.minecraft.item.equipment.trim.ArmorTrimMaterial;
import net.minecraft.item.equipment.trim.ArmorTrimPattern;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;
import net.minecraft.util.Unit;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Locale;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Builds the approximate item the editor shows: a copy of the client's item with the draft applied.
 *
 * <p>Covers names, lore, amount, durability, unbreakable, glint, rarity, stack size, enchantments, the dye color
 * and the armor trim. Attributes, tooltip flags, model data, persistent data and the components of the Special,
 * Equipment, Food and Weapon tabs are not previewed. The item type of the Material tab is previewed. Client
 * thread only.
 */
public final class ItemPreview {

    /** Text kind of a custom name in preview requests. */
    public static final int KIND_CUSTOM_NAME = 0;
    /** Text kind of an item name in preview requests. */
    public static final int KIND_ITEM_NAME = 1;
    /** Text kind of a whole lore (lines separated by a line feed) in preview requests. */
    public static final int KIND_LORE_BLOCK = 3;

    private static final Logger LOGGER = LoggerFactory.getLogger("nbtmanager");
    private static final int MIN_AMOUNT = 1;
    private static final int MAX_AMOUNT = 99;
    private static final int GLINT_ON = 1;
    private static final int GLINT_OFF = 2;
    private static volatile boolean failureLogged;

    private ItemPreview() {
    }

    /**
     * Returns a copy of {@code base} with the draft applied; on any failure returns an unmodified copy.
     *
     * @param text     resolves (kind, MiniMessage text) to the text the server rendered, or a placeholder
     * @param loreText resolves the editor lore lines to the rendered lore lines, or placeholders
     */
    public static ItemStack build(ItemStack base, ItemData draft, MinecraftClient client,
            BiFunction<Integer, String, Text> text, Function<List<String>, List<Text>> loreText) {
        ItemStack stack = withMaterial(base, draft);
        try {
            apply(stack, draft, client, text, loreText);
        } catch (RuntimeException ex) {
            // The preview is cosmetic: never let a component mismatch break the editor.
            if (!failureLogged) {
                failureLogged = true;
                LOGGER.warn("Could not build the item preview", ex);
            }
            return base.copy();
        }
        return stack;
    }

    /** Returns a copy of {@code base} of the item type the draft chooses; the components are kept. */
    private static ItemStack withMaterial(ItemStack base, ItemData draft) {
        Identifier id = Identifier.tryParse(draft.material().material());
        if (id == null || !Registries.ITEM.containsId(id)) {
            return base.copy();
        }
        Item item = Registries.ITEM.get(id);
        return item == base.getItem() ? base.copy() : base.copyComponentsToNewStack(item, base.getCount());
    }

    private static void apply(ItemStack stack, ItemData draft, MinecraftClient client,
            BiFunction<Integer, String, Text> text, Function<List<String>, List<Text>> loreText) {
        ItemData.General general = draft.general();
        String customName = draft.lore().customName();
        setOrRestore(stack, DataComponentTypes.CUSTOM_NAME,
                customName == null ? null : text.apply(KIND_CUSTOM_NAME, customName));
        setOrRestore(stack, DataComponentTypes.ITEM_NAME,
                general.itemName() == null ? null : text.apply(KIND_ITEM_NAME, general.itemName()));
        setOrRestore(stack, DataComponentTypes.LORE, lore(draft.lore().lines(), loreText));
        setOrRestore(stack, DataComponentTypes.MAX_STACK_SIZE, general.maxStackSize());
        setOrRestore(stack, DataComponentTypes.MAX_DAMAGE, general.maxDamage());
        setOrRestore(stack, DataComponentTypes.UNBREAKABLE, general.unbreakable() ? Unit.INSTANCE : null);
        setOrRestore(stack, DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, glint(general.glint()));
        setOrRestore(stack, DataComponentTypes.RARITY, rarity(general.rarity()));

        stack.setCount(Math.max(MIN_AMOUNT, Math.min(MAX_AMOUNT, general.amount())));
        if (general.damageable() && stack.isDamageable()) {
            stack.setDamage(Math.max(0, general.damage()));
        }

        ClientWorld world = client.world;
        if (world != null) {
            Registry<Enchantment> registry = world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
            setOrRestore(stack, DataComponentTypes.ENCHANTMENTS,
                    enchantments(registry, draft.enchants().enchantments()));
            if (draft.enchants().storedSupported()) {
                setOrRestore(stack, DataComponentTypes.STORED_ENCHANTMENTS,
                        enchantments(registry, draft.enchants().stored()));
            }
            applyTrim(stack, world, general.trim());
        }
        applyColor(stack, general.color());
    }

    /** Shows the dye color of leather armor; items that cannot be dyed are left as they are. */
    private static void applyColor(ItemStack stack, ItemData.@Nullable ColorEntry color) {
        if (color == null || stack.get(DataComponentTypes.DYED_COLOR) == null && !color.present()) {
            return;
        }
        if (color.present()) {
            stack.set(DataComponentTypes.DYED_COLOR, new DyedColorComponent(color.rgb()));
        } else {
            setOrRestore(stack, DataComponentTypes.DYED_COLOR, null);
        }
    }

    /** Shows the armor trim; a trim whose material or pattern the client does not know is skipped. */
    private static void applyTrim(ItemStack stack, ClientWorld world, ItemData.@Nullable TrimEntry trim) {
        if (trim == null) {
            return;
        }
        if (!trim.present()) {
            setOrRestore(stack, DataComponentTypes.TRIM, null);
            return;
        }
        Identifier materialId = Identifier.tryParse(trim.material().trim());
        Identifier patternId = Identifier.tryParse(trim.pattern().trim());
        if (materialId == null || patternId == null) {
            return;
        }
        Registry<ArmorTrimMaterial> materials = world.getRegistryManager().getOrThrow(RegistryKeys.TRIM_MATERIAL);
        Registry<ArmorTrimPattern> patterns = world.getRegistryManager().getOrThrow(RegistryKeys.TRIM_PATTERN);
        RegistryEntry<ArmorTrimMaterial> material = materials.getEntry(materialId).orElse(null);
        RegistryEntry<ArmorTrimPattern> pattern = patterns.getEntry(patternId).orElse(null);
        if (material != null && pattern != null) {
            stack.set(DataComponentTypes.TRIM, new ArmorTrim(material, pattern));
        }
    }

    private static @Nullable LoreComponent lore(List<String> lines, Function<List<String>, List<Text>> loreText) {
        return lines.isEmpty() ? null : new LoreComponent(loreText.apply(lines));
    }

    private static @Nullable Boolean glint(int mode) {
        return switch (mode) {
            case GLINT_ON -> Boolean.TRUE;
            case GLINT_OFF -> Boolean.FALSE;
            default -> null;
        };
    }

    private static @Nullable Rarity rarity(String name) {
        if (name.isEmpty()) {
            return null;
        }
        try {
            return Rarity.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            // An unknown rarity name simply keeps the item's own rarity in the preview.
            return null;
        }
    }

    private static @Nullable ItemEnchantmentsComponent enchantments(Registry<Enchantment> registry,
            List<ItemData.EnchantEntry> entries) {
        if (entries.isEmpty()) {
            return null;
        }
        ItemEnchantmentsComponent.Builder builder = new ItemEnchantmentsComponent.Builder(
                ItemEnchantmentsComponent.DEFAULT);
        for (ItemData.EnchantEntry entry : entries) {
            Identifier id = Identifier.tryParse(entry.key().trim());
            int level = entry.level();
            if (id != null && level >= 1) {
                registry.getEntry(id).ifPresent(enchantment -> builder.set(enchantment, level));
            }
        }
        return builder.build();
    }

    /** Sets the component, or restores the item's default when the draft has no value. */
    private static <T> void setOrRestore(ItemStack stack, ComponentType<T> type, @Nullable T value) {
        if (value != null) {
            stack.set(type, value);
            return;
        }
        T fallback = stack.getItem().getComponents().get(type);
        if (fallback != null) {
            stack.set(type, fallback);
        } else {
            stack.remove(type);
        }
    }
}
