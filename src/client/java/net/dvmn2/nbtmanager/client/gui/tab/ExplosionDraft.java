package net.dvmn2.nbtmanager.client.gui.tab;

import net.dvmn2.nbtmanager.client.network.SpecialData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Mutable draft of one firework explosion; the colors are kept as comma separated hex text. */
final class ExplosionDraft {

    /** Explosion shapes in the order the editor cycles through them. */
    static final List<String> TYPES = List.of("ball", "ball_large", "star", "creeper", "burst");

    private static final String LIST_SEPARATOR = ",";
    private static final String HEX_PREFIX = "#";
    private static final int HEX_RADIX = 16;
    private static final int MAX_HEX_DIGITS = 6;
    private static final int MAX_RGB = 0xFFFFFF;
    private static final String DEFAULT_COLOR = "ff0000";

    int type;
    String colors;
    String fade;
    boolean flicker;
    boolean trail;

    private ExplosionDraft(int type, String colors, String fade, boolean flicker, boolean trail) {
        this.type = type;
        this.colors = colors;
        this.fade = fade;
        this.flicker = flicker;
        this.trail = trail;
    }

    static ExplosionDraft of(SpecialData.Explosion explosion) {
        return new ExplosionDraft(Math.max(0, TYPES.indexOf(explosion.type())), format(explosion.colors()),
                format(explosion.fade()), explosion.flicker(), explosion.trail());
    }

    /** Returns a new explosion: a red ball. */
    static ExplosionDraft blank() {
        return new ExplosionDraft(0, DEFAULT_COLOR, "", false, false);
    }

    /** Converts the draft; a color list that cannot be read keeps the colors of {@code fallback}. */
    SpecialData.Explosion toExplosion(SpecialData.@Nullable Explosion fallback) {
        List<Integer> parsedColors = parse(colors);
        List<Integer> parsedFade = parse(fade);
        return new SpecialData.Explosion(TYPES.get(type),
                parsedColors == null ? (fallback == null ? List.of() : fallback.colors()) : parsedColors,
                parsedFade == null ? (fallback == null ? List.of() : fallback.fade()) : parsedFade,
                flicker, trail);
    }

    /** Returns true if both color lists can be read. */
    boolean isValid() {
        return parse(colors) != null && parse(fade) != null;
    }

    /** Appends a color to the color list. */
    void addColor(int rgb) {
        colors = colors.isBlank() ? hex(rgb) : colors.trim() + LIST_SEPARATOR + hex(rgb);
    }

    /** Appends a color to the fade color list. */
    void addFade(int rgb) {
        fade = fade.isBlank() ? hex(rgb) : fade.trim() + LIST_SEPARATOR + hex(rgb);
    }

    private static String format(List<Integer> values) {
        List<String> parts = new ArrayList<>(values.size());
        for (int value : values) {
            parts.add(hex(value));
        }
        return String.join(LIST_SEPARATOR, parts);
    }

    private static String hex(int rgb) {
        return String.format(Locale.ROOT, "%06x", rgb);
    }

    /** Parses comma separated hex colors; returns null when an entry is not a color. */
    private static @Nullable List<Integer> parse(String text) {
        List<Integer> values = new ArrayList<>();
        if (text.isBlank()) {
            return values;
        }
        for (String part : text.split(LIST_SEPARATOR, -1)) {
            String digits = part.trim();
            if (digits.startsWith(HEX_PREFIX)) {
                digits = digits.substring(HEX_PREFIX.length());
            }
            if (digits.isEmpty() || digits.length() > MAX_HEX_DIGITS) {
                return null;
            }
            try {
                int value = Integer.parseInt(digits, HEX_RADIX);
                if (value < 0 || value > MAX_RGB) {
                    return null;
                }
                values.add(value);
            } catch (NumberFormatException ex) {
                // Not a hex number: the whole list is rejected and the caller reports it.
                return null;
            }
        }
        return List.copyOf(values);
    }
}
