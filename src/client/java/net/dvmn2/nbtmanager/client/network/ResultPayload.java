package net.dvmn2.nbtmanager.client.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * S2C {@code dvmn2:nbtm_result}: the outcome of an open or save request.
 * <pre>
 * VarInt  protocol
 * VarInt  resultId    (see {@link EditResult})
 * String  detail      (English description of the problem for INVALID_DATA, max 512 bytes)
 * </pre>
 */
public record ResultPayload(int protocol, int resultId, String detail) implements CustomPayload {

    public static final CustomPayload.Id<ResultPayload> ID =
            new CustomPayload.Id<>(Identifier.of("dvmn2", "nbtm_result"));

    public static final PacketCodec<PacketByteBuf, ResultPayload> CODEC = PacketCodec.of(
            (payload, buf) -> {
                throw new UnsupportedOperationException("Result is only sent by the server");
            },
            buf -> NBTManagerProtocol.decode(buf,
                    body -> new ResultPayload(NBTManagerProtocol.PROTOCOL, body.readVarInt(),
                            body.readString(NBTManagerProtocol.MAX_DETAIL_BYTES)),
                    protocol -> new ResultPayload(protocol, 0, "")));

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
