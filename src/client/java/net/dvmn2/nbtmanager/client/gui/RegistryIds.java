package net.dvmn2.nbtmanager.client.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Set;

/** Identifier lookups against the client's registries; used to validate input and cycle through values. */
public final class RegistryIds {

    private RegistryIds() {
    }

    /** Returns the sorted identifiers of all attributes. */
    public static List<Identifier> attributes() {
        return sorted(Registries.ATTRIBUTE.getIds());
    }

    /** Returns the sorted identifiers of all enchantments known to the connected server. */
    public static List<Identifier> enchantments() {
        ClientWorld world = MinecraftClient.getInstance().world;
        if (world == null) {
            return List.of();
        }
        return sorted(world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getIds());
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

    /** Returns the identifier after the current one in the list, wrapping around; the first when not found. */
    public static String next(List<Identifier> ids, String current) {
        if (ids.isEmpty()) {
            return current;
        }
        Identifier parsed = parse(current);
        int index = parsed == null ? -1 : ids.indexOf(parsed);
        return ids.get((index + 1) % ids.size()).toString();
    }

    private static List<Identifier> sorted(Set<Identifier> ids) {
        return ids.stream().sorted(Comparator.comparing(Identifier::toString)).toList();
    }
}
