package net.dvmn2.nbtmanager.client.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * C2S {@code dvmn2:nbtm_open}: asks the server to open the editor on a player inventory slot.
 * <pre>
 * VarInt  protocol
 * VarInt  slot       (player inventory index: 0-8 hotbar, 9-35 main, 36-39 armor feet to head, 40 off hand)
 * </pre>
 */
public record OpenPayload(int protocol, int slot) implements CustomPayload {

    public static final CustomPayload.Id<OpenPayload> ID =
            new CustomPayload.Id<>(Identifier.of("dvmn2", "nbtm_open"));

    public static final PacketCodec<PacketByteBuf, OpenPayload> CODEC = PacketCodec.of(
            (payload, buf) -> {
                buf.writeVarInt(payload.protocol());
                buf.writeVarInt(payload.slot());
            },
            buf -> {
                throw new UnsupportedOperationException("Open is only sent by the client");
            });

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
