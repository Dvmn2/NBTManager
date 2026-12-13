package net.dvmn2.nbtmanager.client.network;

import java.util.List;

/**
 * The Material section: the item type of an item and the types it can be changed to. The wire format is described
 * in {@link ItemPayload}.
 *
 * <p>In a snapshot {@code options} lists every type the item can become, the current one included, weakest tier
 * first; an empty list means the item type cannot be changed. A save carries only {@code material}.
 *
 * @param material item type key, such as {@code minecraft:iron_sword}
 * @param options  item type keys the item can become
 */
public record MaterialData(String material, List<String> options) {
}
