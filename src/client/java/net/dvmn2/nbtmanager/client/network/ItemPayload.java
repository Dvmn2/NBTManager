package net.dvmn2.nbtmanager.client.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * S2C {@code dvmn2:nbtm_item}: the full state of the item the editor opens on. It replaces any earlier state.
 * <pre>
 * VarInt    protocol
 * VarInt    slot
 * VarLong   fingerprint        (echoed back in the save message)
 * VarInt    tabMask            (tabs this player may edit)
 * String    itemType           (namespace:path, max 256 bytes)
 * VarInt    flagCount; String[] allFlags    (every ItemFlag name the server knows)
 * VarInt    slotCount; { VarInt slot, VarLong fingerprint }[slotCount]
 *                              (the other inventory slots, to name an item as the use remainder; empty without
 *                              the Food tab)
 * General:    Boolean hasItemName, [String]; VarInt amount;
 *             Boolean hasMaxStackSize, [VarInt]; Boolean damageable,
 *             [VarInt damage, Boolean hasMaxDamage, [VarInt]]; Boolean unbreakable; VarInt glint;
 *             String rarity; String itemModel; Boolean hasModelData,
 *             [VarInt n, Float[n]; VarInt n, Boolean[n]; VarInt n, String[n]];
 *             VarInt repairCost; Boolean colorSupported, [Boolean hasColor, [VarInt rgb]];
 *             Boolean trimSupported, [Boolean hasTrim, [String material, String pattern]]
 * Lore:       Boolean hasCustomName, [String]; VarInt n, String[n] lines
 * Enchants:   VarInt n, { String key, VarInt level }[n]; Boolean storedSupported,
 *             [VarInt n, { String key, VarInt level }[n]]
 * Attributes: VarInt n, { String attribute, String id, Double amount, VarInt operation, String slot }[n]
 * Tooltip:    Boolean hideTooltip; VarInt n, String[n] flags; String style
 * Data:       VarInt n, { String key, VarInt type, String value }[n]
 * Special:    see {@link SpecialCodec}
 * Equipment, Food, Weapon: see {@link ComponentCodec}
 * Material:   String material; VarInt n, String[n] options    (the current item type, then every type the item can
 *             become, weakest tier first, the current one included; empty when it cannot be changed)
 * </pre>
 *
 * @param slotFingerprints fingerprints of the other inventory slots, by Bukkit slot number
 */
public record ItemPayload(int protocol, int slot, long fingerprint, int tabMask, String itemType,
        List<String> allFlags, List<SlotFingerprint> slotFingerprints, ItemData data) implements CustomPayload {

    public static final CustomPayload.Id<ItemPayload> ID =
            new CustomPayload.Id<>(Identifier.of("dvmn2", "nbtm_item"));

    public static final PacketCodec<PacketByteBuf, ItemPayload> CODEC = PacketCodec.of(
            (payload, buf) -> {
                throw new UnsupportedOperationException("Item is only sent by the server");
            },
            buf -> NBTManagerProtocol.decode(buf, ItemPayload::decodeBody, ItemPayload::unsupported));

    private static ItemPayload decodeBody(PacketByteBuf buf) {
        int slot = buf.readVarInt();
        long fingerprint = buf.readVarLong();
        int tabMask = buf.readVarInt();
        String itemType = buf.readString(NBTManagerProtocol.MAX_ID_BYTES);
        List<String> allFlags = ItemData.readStrings(buf, NBTManagerProtocol.MAX_FLAGS,
                NBTManagerProtocol.MAX_ID_BYTES);
        List<SlotFingerprint> slotFingerprints = readSlotFingerprints(buf);
        return new ItemPayload(NBTManagerProtocol.PROTOCOL, slot, fingerprint, tabMask, itemType, allFlags,
                slotFingerprints, ItemData.read(buf));
    }

    private static List<SlotFingerprint> readSlotFingerprints(PacketByteBuf buf) {
        int count = NBTManagerProtocol.readCount(buf, NBTManagerProtocol.MAX_SLOT_FINGERPRINTS);
        List<SlotFingerprint> entries = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            int slot = buf.readVarInt();
            entries.add(new SlotFingerprint(slot, buf.readVarLong()));
        }
        return List.copyOf(entries);
    }

    private static ItemPayload unsupported(int protocol) {
        return new ItemPayload(protocol, 0, 0L, 0, "", List.of(), List.of(), ItemData.empty());
    }

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
