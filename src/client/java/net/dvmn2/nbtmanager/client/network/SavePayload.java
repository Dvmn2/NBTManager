package net.dvmn2.nbtmanager.client.network;

import io.netty.buffer.Unpooled;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * C2S {@code dvmn2:nbtm_save}: the edited sections of an item. Only tabs the player changed are sent.
 * <pre>
 * VarInt    protocol
 * VarInt    slot
 * VarLong   fingerprint      (from the item message)
 * VarInt    sectionMask      (bit per Tab, see {@link Tab})
 * then, for each set bit in tab order, the section as described in {@link ItemPayload}; the Data section is
 * VarInt setCount, { String key, VarInt type, String value }[], VarInt removeCount, String[] removedKeys;
 * the Special, Equipment, Food and Weapon sections are written as in the item message; the Material section is
 * String material, VarInt 0 (the requested item type, no options)
 * </pre>
 *
 * @param data     the edited state
 * @param original the state the editor was opened on; used to compute removed persistent data keys
 */
public record SavePayload(int protocol, int slot, long fingerprint, int sectionMask, ItemData data,
        ItemData original) implements CustomPayload {

    public static final CustomPayload.Id<SavePayload> ID =
            new CustomPayload.Id<>(Identifier.of("dvmn2", "nbtm_save"));

    public static final PacketCodec<PacketByteBuf, SavePayload> CODEC = PacketCodec.of(
            (payload, buf) -> {
                buf.writeVarInt(payload.protocol());
                buf.writeVarInt(payload.slot());
                buf.writeVarLong(payload.fingerprint());
                buf.writeVarInt(payload.sectionMask());
                payload.data().write(buf, payload.sectionMask(), payload.original());
            },
            buf -> {
                throw new UnsupportedOperationException("Save is only sent by the client");
            });

    /** Returns the encoded size in bytes, or -1 if the content exceeds a protocol limit. */
    public int encodedSize() {
        PacketByteBuf probe = new PacketByteBuf(Unpooled.buffer());
        try {
            CODEC.encode(probe, this);
            return probe.readableBytes();
        } catch (RuntimeException ex) {
            // A collection or a string above a protocol limit (IllegalArgumentException, EncoderException).
            return -1;
        } finally {
            probe.release();
        }
    }

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
