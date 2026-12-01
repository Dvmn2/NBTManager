package net.dvmn2.nbtmanager.client.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

import java.util.List;

/**
 * C2S {@code dvmn2:nbtm_preview_req}: asks the server to render editor texts the way it would store them.
 * <pre>
 * VarInt  protocol
 * VarInt  requestId     (echoed in the reply)
 * VarInt  count
 * { VarInt kind, String text }[count]
 * kind: 0 custom name, 1 item name, 2 one lore line (not sent by this mod),
 *       3 whole lore, lines separated by '\n' (max 24000 bytes)
 * </pre>
 */
public record PreviewRequestPayload(int protocol, int requestId, List<Entry> entries) implements CustomPayload {

    public static final CustomPayload.Id<PreviewRequestPayload> ID =
            new CustomPayload.Id<>(Identifier.of("dvmn2", "nbtm_preview_req"));

    public static final PacketCodec<PacketByteBuf, PreviewRequestPayload> CODEC = PacketCodec.of(
            (payload, buf) -> {
                buf.writeVarInt(payload.protocol());
                buf.writeVarInt(payload.requestId());
                NBTManagerProtocol.writeCount(buf, payload.entries().size(), NBTManagerProtocol.MAX_PREVIEW_ENTRIES);
                for (Entry entry : payload.entries()) {
                    buf.writeVarInt(entry.kind());
                    buf.writeString(entry.text());
                }
            },
            buf -> {
                throw new UnsupportedOperationException("Preview requests are only sent by the client");
            });

    /** One text to render; {@code kind} is 0 custom name, 1 item name or 3 whole lore. */
    public record Entry(int kind, String text) {
    }

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
