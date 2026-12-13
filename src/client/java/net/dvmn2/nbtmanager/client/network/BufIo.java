package net.dvmn2.nbtmanager.client.network;

import net.minecraft.network.PacketByteBuf;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Building blocks shared by the section codecs, twins of the plugin's {@code WireIo}: bounded collections,
 * optional values and the shared {@link EffectEntry} format.
 *
 * <pre>
 * Effect = String type, VarInt duration, VarInt amplifier, Boolean ambient, Boolean particles, Boolean icon
 * </pre>
 */
final class BufIo {

    private BufIo() {
    }

    static void writeOptionalString(PacketByteBuf buf, @Nullable String value) {
        buf.writeBoolean(value != null);
        if (value != null) {
            buf.writeString(value);
        }
    }

    static @Nullable String readOptionalString(PacketByteBuf buf, int maxChars) {
        return buf.readBoolean() ? buf.readString(maxChars) : null;
    }

    static void writeStrings(PacketByteBuf buf, List<String> values, int maxCount) {
        NBTManagerProtocol.writeCount(buf, values.size(), maxCount);
        for (String value : values) {
            buf.writeString(value);
        }
    }

    /** Writes a short identifier: a key, an enum name or a color name. */
    static void writeId(PacketByteBuf buf, String value) {
        buf.writeString(value);
    }

    static String readId(PacketByteBuf buf) {
        return buf.readString(NBTManagerProtocol.MAX_ID_BYTES);
    }

    static void writeMode(PacketByteBuf buf, ComponentMode mode) {
        buf.writeVarInt(mode.getId());
    }

    /** Reads a component mode; an unknown id makes the whole message malformed, so it is ignored. */
    static ComponentMode readMode(PacketByteBuf buf) {
        int id = buf.readVarInt();
        ComponentMode mode = ComponentMode.fromId(id);
        if (mode == null) {
            throw new IllegalArgumentException("Unknown component mode " + id);
        }
        return mode;
    }

    static void writeEffects(PacketByteBuf buf, List<EffectEntry> effects) {
        NBTManagerProtocol.writeCount(buf, effects.size(), NBTManagerProtocol.MAX_EFFECTS);
        for (EffectEntry effect : effects) {
            writeEffect(buf, effect);
        }
    }

    static List<EffectEntry> readEffects(PacketByteBuf buf) {
        int count = NBTManagerProtocol.readCount(buf, NBTManagerProtocol.MAX_EFFECTS);
        List<EffectEntry> effects = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            effects.add(readEffect(buf));
        }
        return List.copyOf(effects);
    }

    private static void writeEffect(PacketByteBuf buf, EffectEntry effect) {
        writeId(buf, effect.type());
        buf.writeVarInt(effect.duration());
        buf.writeVarInt(effect.amplifier());
        buf.writeBoolean(effect.ambient());
        buf.writeBoolean(effect.particles());
        buf.writeBoolean(effect.icon());
    }

    private static EffectEntry readEffect(PacketByteBuf buf) {
        String type = readId(buf);
        int duration = buf.readVarInt();
        int amplifier = buf.readVarInt();
        boolean ambient = buf.readBoolean();
        boolean particles = buf.readBoolean();
        return new EffectEntry(type, duration, amplifier, ambient, particles, buf.readBoolean());
    }
}
