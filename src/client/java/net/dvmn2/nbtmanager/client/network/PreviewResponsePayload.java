package net.dvmn2.nbtmanager.client.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

import java.util.List;

/**
 * S2C {@code dvmn2:nbtm_preview_res}: the rendered texts of a preview request, as component JSON, in request order.
 * <pre>
 * VarInt  protocol
 * VarInt  requestId
 * VarInt  count
 * String[count] componentJson    (max 65536 bytes each; empty when the text was rejected;
 *                                 a JSON array with one component per lore line for kind 3)
 * </pre>
 */
public record PreviewResponsePayload(int protocol, int requestId, List<String> json) implements CustomPayload {

    public static final CustomPayload.Id<PreviewResponsePayload> ID =
            new CustomPayload.Id<>(Identifier.of("dvmn2", "nbtm_preview_res"));

    public static final PacketCodec<PacketByteBuf, PreviewResponsePayload> CODEC = PacketCodec.of(
            (payload, buf) -> {
                throw new UnsupportedOperationException("Preview replies are only sent by the server");
            },
            buf -> NBTManagerProtocol.decode(buf,
                    body -> new PreviewResponsePayload(NBTManagerProtocol.PROTOCOL, body.readVarInt(),
                            ItemData.readStrings(body, NBTManagerProtocol.MAX_PREVIEW_ENTRIES,
                                    NBTManagerProtocol.MAX_JSON_BYTES)),
                    protocol -> new PreviewResponsePayload(protocol, 0, List.of())));

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
