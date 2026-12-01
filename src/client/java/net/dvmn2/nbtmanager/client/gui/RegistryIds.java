package net.dvmn2.nbtmanager.client.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Identifier lookups against the client's registries; used to validate input and to fill the pickers. */
public final class RegistryIds {

    /** One selectable registry entry: its identifier and the name shown to the player. */
    public record Choice(Identifier id, Text name) {

        /** Returns true if the lower-case {@code needle} occurs in the name or in the identifier. */
        public boolean matches(String needle) {
            return name.getString().toLowerCase(Locale.ROOT).contains(needle)
                    || id.toString().contains(needle);
        }

        /** Returns the picker row for this entry; {@code used} marks it as already present. */
        public PickerScreen.Entry<Identifier> toEntry(boolean used) {
            MutableText shownName = name.copy();
            if (used) {
                shownName.formatted(Formatting.GREEN);
            }
            MutableText label = Text.empty().append(shownName)
                    .append(Text.literal("  " + id).formatted(Formatting.GRAY));
            if (used) {
                label.append(Text.literal("  ")).append(Text.translatable("nbtmanager.picker.used")
                        .formatted(Formatting.GREEN));
            }
            return new PickerScreen.Entry<>(id, label, name.getString() + " " + id);
        }
    }

    private RegistryIds() {
    }

    /** Returns every attribute, sorted by displayed name. */
    public static List<Choice> attributeChoices() {
        List<Choice> choices = new ArrayList<>();
        for (Identifier id : Registries.ATTRIBUTE.getIds()) {
            EntityAttribute attribute = Registries.ATTRIBUTE.get(id);
            if (attribute != null) {
                choices.add(new Choice(id, Text.translatable(attribute.getTranslationKey())));
            }
        }
        return sorted(choices);
    }

    /** Returns every enchantment known to the connected server, sorted by displayed name. */
    public static List<Choice> enchantmentChoices() {
        ClientWorld world = MinecraftClient.getInstance().world;
        if (world == null) {
            return List.of();
        }
        Registry<Enchantment> registry = world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
        List<Choice> choices = new ArrayList<>();
        for (Identifier id : registry.getIds()) {
            Enchantment enchantment = registry.get(id);
            if (enchantment != null) {
                choices.add(new Choice(id, enchantment.description()));
            }
        }
        return sorted(choices);
    }

    public static boolean hasAttribute(Identifier id) {
        return Registries.ATTRIBUTE.containsId(id);
    }

    public static boolean hasEnchantment(Identifier id) {
        ClientWorld world = MinecraftClient.getInstance().world;
        return world != null && world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).containsId(id);
    }

    /** Parses input; a missing namespace becomes {@code minecraft:}. Returns null if the text is not an identifier. */
    public static @Nullable Identifier parse(String text) {
        return Identifier.tryParse(text.trim());
    }

    private static List<Choice> sorted(List<Choice> choices) {
        return choices.stream()
                .sorted(Comparator.comparing((Choice choice) -> choice.name().getString().toLowerCase(Locale.ROOT))
                        .thenComparing(choice -> choice.id().toString()))
                .toList();
    }
}
