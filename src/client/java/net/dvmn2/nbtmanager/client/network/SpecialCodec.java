package net.dvmn2.nbtmanager.client.network;

import net.minecraft.network.PacketByteBuf;

import java.util.ArrayList;
import java.util.List;

/**
 * Wire format of the Special section ({@link SpecialData}); the twin of the plugin's {@code SpecialCodec}. Every
 * part starts with a Boolean that tells whether the part is present; an absent part has no further bytes.
 *
 * <pre>
 * Special =
 *   Boolean potion,   [String baseType, VarInt n, Effect[n]]
 *   Boolean stew,     [VarInt n, { String type, VarInt duration }[n]]
 *   Boolean book,     [Boolean hasTitle, [String]; Boolean hasAuthor, [String]; String generation]
 *   Boolean skull,    [String owner]
 *   Boolean compass,  [Boolean hasLodestone, [String world, VarInt x, VarInt y, VarInt z]; Boolean tracked]
 *   Boolean horn,     [String instrument]
 *   Boolean axolotl,  [String variant]
 *   Boolean fish,     [String pattern, String bodyColor, String patternColor]
 *   Boolean rocket,   [VarInt power, VarInt n, Explosion[n]]
 *   Boolean star,     [Boolean hasExplosion, [Explosion]]
 *   Boolean banner,   [Boolean baseSupported, [Boolean hasBase, [String color]];
 *                      VarInt n, { String pattern, String color }[n]]
 * Explosion = String type; VarInt n, VarInt[n] colors; VarInt n, VarInt[n] fade; Boolean flicker; Boolean trail
 * </pre>
 *
 * <p>A stew effect carries only its type and duration. Colors are RGB integers.
 */
final class SpecialCodec {

    private SpecialCodec() {
    }

    // ---------- Reading ----------

    static SpecialData read(PacketByteBuf buf) {
        SpecialData.Potion potion = null;
        if (buf.readBoolean()) {
            String baseType = BufIo.readId(buf);
            potion = new SpecialData.Potion(baseType, BufIo.readEffects(buf));
        }
        SpecialData.Stew stew = buf.readBoolean() ? readStew(buf) : null;
        SpecialData.Book book = null;
        if (buf.readBoolean()) {
            String title = BufIo.readOptionalString(buf, NBTManagerProtocol.MAX_ID_BYTES);
            String author = BufIo.readOptionalString(buf, NBTManagerProtocol.MAX_ID_BYTES);
            book = new SpecialData.Book(title, author, BufIo.readId(buf));
        }
        SpecialData.Skull skull = buf.readBoolean() ? new SpecialData.Skull(BufIo.readId(buf)) : null;
        SpecialData.Compass compass = buf.readBoolean() ? readCompass(buf) : null;
        SpecialData.Horn horn = buf.readBoolean() ? new SpecialData.Horn(BufIo.readId(buf)) : null;
        SpecialData.Axolotl axolotl = buf.readBoolean() ? new SpecialData.Axolotl(BufIo.readId(buf)) : null;
        SpecialData.Fish fish = null;
        if (buf.readBoolean()) {
            String pattern = BufIo.readId(buf);
            String bodyColor = BufIo.readId(buf);
            fish = new SpecialData.Fish(pattern, bodyColor, BufIo.readId(buf));
        }
        SpecialData.Rocket rocket = buf.readBoolean() ? readRocket(buf) : null;
        SpecialData.Star star = null;
        if (buf.readBoolean()) {
            star = new SpecialData.Star(buf.readBoolean() ? readExplosion(buf) : null);
        }
        SpecialData.Banner banner = buf.readBoolean() ? readBanner(buf) : null;
        return new SpecialData(potion, stew, book, skull, compass, horn, axolotl, fish, rocket, star, banner);
    }

    private static SpecialData.Stew readStew(PacketByteBuf buf) {
        int count = NBTManagerProtocol.readCount(buf, NBTManagerProtocol.MAX_EFFECTS);
        List<EffectEntry> effects = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            String type = BufIo.readId(buf);
            effects.add(EffectEntry.stew(type, buf.readVarInt()));
        }
        return new SpecialData.Stew(List.copyOf(effects));
    }

    private static SpecialData.Compass readCompass(PacketByteBuf buf) {
        SpecialData.Lodestone lodestone = null;
        if (buf.readBoolean()) {
            String world = BufIo.readId(buf);
            int x = buf.readVarInt();
            int y = buf.readVarInt();
            lodestone = new SpecialData.Lodestone(world, x, y, buf.readVarInt());
        }
        return new SpecialData.Compass(lodestone, buf.readBoolean());
    }

    private static SpecialData.Rocket readRocket(PacketByteBuf buf) {
        int power = buf.readVarInt();
        int count = NBTManagerProtocol.readCount(buf, NBTManagerProtocol.MAX_EXPLOSIONS);
        List<SpecialData.Explosion> explosions = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            explosions.add(readExplosion(buf));
        }
        return new SpecialData.Rocket(power, List.copyOf(explosions));
    }

    private static SpecialData.Explosion readExplosion(PacketByteBuf buf) {
        String type = BufIo.readId(buf);
        List<Integer> colors = readColors(buf);
        List<Integer> fade = readColors(buf);
        boolean flicker = buf.readBoolean();
        return new SpecialData.Explosion(type, colors, fade, flicker, buf.readBoolean());
    }

    private static List<Integer> readColors(PacketByteBuf buf) {
        int count = NBTManagerProtocol.readCount(buf, NBTManagerProtocol.MAX_FIREWORK_COLORS);
        List<Integer> colors = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            colors.add(buf.readVarInt());
        }
        return List.copyOf(colors);
    }

    private static SpecialData.Banner readBanner(PacketByteBuf buf) {
        boolean baseSupported = buf.readBoolean();
        String baseColor = baseSupported ? BufIo.readOptionalString(buf, NBTManagerProtocol.MAX_ID_BYTES) : null;
        int count = NBTManagerProtocol.readCount(buf, NBTManagerProtocol.MAX_PATTERNS);
        List<SpecialData.PatternEntry> patterns = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            String pattern = BufIo.readId(buf);
            patterns.add(new SpecialData.PatternEntry(pattern, BufIo.readId(buf)));
        }
        return new SpecialData.Banner(baseSupported, baseColor, List.copyOf(patterns));
    }

    // ---------- Writing ----------

    static void write(PacketByteBuf buf, SpecialData data) {
        SpecialData.Potion potion = data.potion();
        buf.writeBoolean(potion != null);
        if (potion != null) {
            BufIo.writeId(buf, potion.baseType());
            BufIo.writeEffects(buf, potion.effects());
        }
        SpecialData.Stew stew = data.stew();
        buf.writeBoolean(stew != null);
        if (stew != null) {
            NBTManagerProtocol.writeCount(buf, stew.effects().size(), NBTManagerProtocol.MAX_EFFECTS);
            for (EffectEntry effect : stew.effects()) {
                BufIo.writeId(buf, effect.type());
                buf.writeVarInt(effect.duration());
            }
        }
        SpecialData.Book book = data.book();
        buf.writeBoolean(book != null);
        if (book != null) {
            BufIo.writeOptionalString(buf, book.title());
            BufIo.writeOptionalString(buf, book.author());
            BufIo.writeId(buf, book.generation());
        }
        SpecialData.Skull skull = data.skull();
        buf.writeBoolean(skull != null);
        if (skull != null) {
            BufIo.writeId(buf, skull.owner());
        }
        SpecialData.Compass compass = data.compass();
        buf.writeBoolean(compass != null);
        if (compass != null) {
            writeCompass(buf, compass);
        }
        writeSimpleParts(buf, data);
    }

    /** Writes the horn, bucket, firework and banner parts. */
    private static void writeSimpleParts(PacketByteBuf buf, SpecialData data) {
        buf.writeBoolean(data.horn() != null);
        if (data.horn() != null) {
            BufIo.writeId(buf, data.horn().instrument());
        }
        buf.writeBoolean(data.axolotl() != null);
        if (data.axolotl() != null) {
            BufIo.writeId(buf, data.axolotl().variant());
        }
        SpecialData.Fish fish = data.fish();
        buf.writeBoolean(fish != null);
        if (fish != null) {
            BufIo.writeId(buf, fish.pattern());
            BufIo.writeId(buf, fish.bodyColor());
            BufIo.writeId(buf, fish.patternColor());
        }
        SpecialData.Rocket rocket = data.rocket();
        buf.writeBoolean(rocket != null);
        if (rocket != null) {
            buf.writeVarInt(rocket.power());
            NBTManagerProtocol.writeCount(buf, rocket.explosions().size(), NBTManagerProtocol.MAX_EXPLOSIONS);
            for (SpecialData.Explosion explosion : rocket.explosions()) {
                writeExplosion(buf, explosion);
            }
        }
        SpecialData.Star star = data.star();
        buf.writeBoolean(star != null);
        if (star != null) {
            buf.writeBoolean(star.explosion() != null);
            if (star.explosion() != null) {
                writeExplosion(buf, star.explosion());
            }
        }
        SpecialData.Banner banner = data.banner();
        buf.writeBoolean(banner != null);
        if (banner != null) {
            writeBanner(buf, banner);
        }
    }

    private static void writeCompass(PacketByteBuf buf, SpecialData.Compass compass) {
        SpecialData.Lodestone lodestone = compass.lodestone();
        buf.writeBoolean(lodestone != null);
        if (lodestone != null) {
            BufIo.writeId(buf, lodestone.world());
            buf.writeVarInt(lodestone.x());
            buf.writeVarInt(lodestone.y());
            buf.writeVarInt(lodestone.z());
        }
        buf.writeBoolean(compass.tracked());
    }

    private static void writeExplosion(PacketByteBuf buf, SpecialData.Explosion explosion) {
        BufIo.writeId(buf, explosion.type());
        writeColors(buf, explosion.colors());
        writeColors(buf, explosion.fade());
        buf.writeBoolean(explosion.flicker());
        buf.writeBoolean(explosion.trail());
    }

    private static void writeColors(PacketByteBuf buf, List<Integer> colors) {
        NBTManagerProtocol.writeCount(buf, colors.size(), NBTManagerProtocol.MAX_FIREWORK_COLORS);
        for (int color : colors) {
            buf.writeVarInt(color);
        }
    }

    private static void writeBanner(PacketByteBuf buf, SpecialData.Banner banner) {
        buf.writeBoolean(banner.baseSupported());
        if (banner.baseSupported()) {
            BufIo.writeOptionalString(buf, banner.baseColor());
        }
        NBTManagerProtocol.writeCount(buf, banner.patterns().size(), NBTManagerProtocol.MAX_PATTERNS);
        for (SpecialData.PatternEntry entry : banner.patterns()) {
            BufIo.writeId(buf, entry.pattern());
            BufIo.writeId(buf, entry.color());
        }
    }
}
