package net.dvmn2.nbtmanager.client.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * S2C {@code dvmn2:nbtm_hello}: tells the client which tabs it may use and the current limits.
 * Visual only; the server re-checks permissions on every request.
 * <pre>
 * VarInt  protocol
 * VarInt  tabMask          (bit per Tab, see {@link Tab})
 * VarInt  maxTextLength    (characters per name or lore line)
 * VarInt  maxLoreLines
 * VarInt  maxEnchantLevel
 * </pre>
 */
public record HelloPayload(int protocol, int tabMask, int maxTextLength, int maxLoreLines, int maxEnchantLevel)
        implements CustomPayload {

    public static final CustomPayload.Id<HelloPayload> ID =
            new CustomPayload.Id<>(Identifier.of("dvmn2", "nbtm_hello"));

    public static final PacketCodec<PacketByteBuf, HelloPayload> CODEC = PacketCodec.of(
            (payload, buf) -> {
                throw new UnsupportedOperationException("Hello is only sent by the server");
            },
            buf -> NBTManagerProtocol.decode(buf,
                    body -> new HelloPayload(NBTManagerProtocol.PROTOCOL, body.readVarInt(), body.readVarInt(),
                            body.readVarInt(), body.readVarInt()),
                    protocol -> new HelloPayload(protocol, 0, 0, 0, 0)));

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
