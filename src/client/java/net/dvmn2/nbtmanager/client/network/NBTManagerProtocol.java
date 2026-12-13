package net.dvmn2.nbtmanager.client.network;

import net.minecraft.network.PacketByteBuf;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import java.util.function.IntFunction;

/**
 * Protocol version and size limits shared with the server plugin.
 *
 * <p>Every constant has a twin in the plugin's {@code Channels}; change both together and bump
 * {@link #PROTOCOL}.
 */
public final class NBTManagerProtocol {

    /** Protocol version; the first field of every message. */
    public static final int PROTOCOL = 7;

    /** Largest encoded text, bytes. */
    public static final int MAX_TEXT_BYTES = 4096;
    /** Largest preview text, UTF-16 units; a whole lore block. */
    public static final int MAX_PREVIEW_TEXT_CHARS = 6000;
    /** Largest encoded identifier, bytes. */
    public static final int MAX_ID_BYTES = 256;
    /** Largest encoded persistent data value, bytes. */
    public static final int MAX_VALUE_BYTES = 1024;
    /** Largest encoded value of a rejection reason, bytes. */
    public static final int MAX_PROBLEM_ARG_BYTES = 256;
    /** Most values of a rejection reason. */
    public static final int MAX_PROBLEM_ARGS = 4;
    /** Largest configurable text length, characters; the server's limit for names and lore lines. */
    public static final int MAX_TEXT_CHARS = 1024;
    /** Highest enchantment level the server may announce. */
    public static final int MAX_ENCHANT_LEVEL = 255;
    /** Largest encoded component JSON of a preview line, bytes. */
    public static final int MAX_JSON_BYTES = 65536;
    /** Largest number of lore lines. */
    public static final int MAX_LORE_LINES = 128;
    /** Largest number of enchantment, attribute or data entries. */
    public static final int MAX_ENTRIES = 64;
    /** Largest number of item types an item can be changed to. */
    public static final int MAX_MATERIAL_OPTIONS = 16;
    /** Largest number of item flags. */
    public static final int MAX_FLAGS = 32;
    /** Largest number of custom model data values per list. */
    public static final int MAX_MODEL_VALUES = 32;
    /** Largest number of texts in one preview request. */
    public static final int MAX_PREVIEW_ENTRIES = MAX_LORE_LINES + 2;
    /** Largest number of potion effects of one potion, stew or consume effect. */
    public static final int MAX_EFFECTS = 32;
    /** Largest number of consume effects of one item. */
    public static final int MAX_CONSUME_EFFECTS = 16;
    /** Largest number of firework explosions on one rocket. */
    public static final int MAX_EXPLOSIONS = 32;
    /** Largest number of colors in one firework color list. */
    public static final int MAX_FIREWORK_COLORS = 32;
    /** Largest number of banner patterns. */
    public static final int MAX_PATTERNS = 32;
    /** Highest player inventory slot index (off hand). */
    public static final int MAX_SLOT = 40;
    /** Largest number of slot fingerprints in an item message: every inventory slot. */
    public static final int MAX_SLOT_FINGERPRINTS = MAX_SLOT + 1;
    /** Largest save message, bytes; the vanilla client-to-server custom payload limit is 32767. */
    public static final int MAX_SAVE_BYTES = 30000;

    private static final Logger LOGGER = LoggerFactory.getLogger("nbtmanager");
    private static final AtomicBoolean MALFORMED_LOGGED = new AtomicBoolean();
    private static final int INVALID_PROTOCOL = -1;

    private NBTManagerProtocol() {
    }

    /**
     * Decodes a server message safely.
     *
     * <p>A message of another protocol version or a malformed one never throws: the rest of the buffer is
     * discarded and {@code unsupported} builds a placeholder that the receiver ignores because its
     * {@code protocol} differs from {@link #PROTOCOL}.
     *
     * @param buf         the buffer positioned at the start of the message
     * @param body        reads the fields that follow the protocol number
     * @param unsupported builds the placeholder from the protocol number that was read
     */
    public static <T> T decode(PacketByteBuf buf, Function<PacketByteBuf, T> body, IntFunction<T> unsupported) {
        int protocol = INVALID_PROTOCOL;
        try {
            protocol = buf.readVarInt();
            if (protocol == PROTOCOL) {
                T value = body.apply(buf);
                drain(buf);
                return value;
            }
        } catch (RuntimeException ex) {
            // Never let a bad packet disconnect the client; log once and ignore the message.
            if (MALFORMED_LOGGED.compareAndSet(false, true)) {
                LOGGER.warn("Ignoring a malformed message from the server", ex);
            }
            protocol = INVALID_PROTOCOL;
        }
        drain(buf);
        return unsupported.apply(protocol);
    }

    /** Reads a collection size and rejects values outside {@code 0..max}. */
    public static int readCount(PacketByteBuf buf, int max) {
        int count = buf.readVarInt();
        if (count < 0 || count > max) {
            throw new IllegalArgumentException("Collection size out of range: " + count);
        }
        return count;
    }

    /** Writes a collection size, rejecting values above {@code max}. */
    public static void writeCount(PacketByteBuf buf, int count, int max) {
        if (count > max) {
            throw new IllegalArgumentException("Collection larger than " + max);
        }
        buf.writeVarInt(count);
    }

    private static void drain(PacketByteBuf buf) {
        buf.skipBytes(buf.readableBytes());
    }
}
