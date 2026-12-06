package net.dvmn2.nbtmanager.client.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * S2C {@code dvmn2:nbtm_result}: the outcome of an open or save request.
 * <pre>
 * VarInt   protocol
 * VarInt   resultId    (see {@link EditResult})
 * VarInt   problemId   (see {@link EditProblem}; 0 when there is no reason)
 * VarInt   argCount    (at most 4)
 * String[] args        (values of the problem's message, each at most 256 bytes)
 * </pre>
 */
public record ResultPayload(int protocol, int resultId, int problemId, List<String> args) implements CustomPayload {

    public static final CustomPayload.Id<ResultPayload> ID =
            new CustomPayload.Id<>(Identifier.of("dvmn2", "nbtm_result"));

    public static final PacketCodec<PacketByteBuf, ResultPayload> CODEC = PacketCodec.of(
            (payload, buf) -> {
                throw new UnsupportedOperationException("Result is only sent by the server");
            },
            buf -> NBTManagerProtocol.decode(buf, ResultPayload::read,
                    protocol -> new ResultPayload(protocol, 0, 0, List.of())));

    private static ResultPayload read(PacketByteBuf body) {
        int resultId = body.readVarInt();
        int problemId = body.readVarInt();
        int count = NBTManagerProtocol.readCount(body, NBTManagerProtocol.MAX_PROBLEM_ARGS);
        List<String> args = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            args.add(body.readString(NBTManagerProtocol.MAX_PROBLEM_ARG_BYTES));
        }
        return new ResultPayload(NBTManagerProtocol.PROTOCOL, resultId, problemId, List.copyOf(args));
    }

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
