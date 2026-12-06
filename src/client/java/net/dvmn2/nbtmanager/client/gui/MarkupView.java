package net.dvmn2.nbtmanager.client.gui;

import net.minecraft.text.Style;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * The formatted reading of MiniMessage source: the text a player sees once the tags are applied, the style of every
 * visible character and where each visible character lives in the source.
 *
 * <p>Only tags that change how text looks are understood: decorations, colors, {@code gradient}, {@code rainbow},
 * {@code transition} and {@code reset}. {@code font} and {@code shadow} are hidden without any effect, and
 * {@code br} is a line break. Everything else, including a tag that is malformed or closed without being opened,
 * stays visible as the characters it is made of, which is also what the server does with it. That includes
 * {@code click}, {@code hover} and {@code insertion}: the server leaves them as plain text unless its configuration
 * allows them, so a server that does allow them shows more in its own preview than this view hides. The server's
 * rendering stays authoritative: this class is only the editor's approximation of it, and gradient phases are
 * ignored.
 *
 * <p>Immutable; client thread only. Positions are UTF-16 indices.
 */
final class MarkupView {

    /** A text with the changes that an edit of the visible text made to the source. */
    record Edit(String source, int cursor) {
    }

    private static final String LINE_BREAK_TAG = "br";
    private static final String NEWLINE_TAG = "newline";
    private static final int HEX_LENGTH = 6;
    private static final int HEX_RADIX = 16;
    /** A tag that is opened and closed again at once, such as {@code <red></red>}. */
    private static final Pattern EMPTY_PAIR = Pattern.compile("<([a-zA-Z_]+)(?::[^<>]*)?></\\1>");
    private static final int MAX_STACK = 64;
    /** Longest tag read, characters; a longer stretch is shown as text, which bounds the cost of a stray bracket. */
    private static final int MAX_TAG_LENGTH = 512;
    private static final int DEFAULT_GRADIENT_END = 0x000000;
    private static final int WHITE = 0xFFFFFF;
    private static final int CHANNEL_MASK = 0xFF;
    private static final int RED_SHIFT = 16;
    private static final int GREEN_SHIFT = 8;

    private static final Map<String, Integer> COLORS = Map.ofEntries(
            Map.entry("black", 0x000000), Map.entry("dark_blue", 0x0000AA), Map.entry("dark_green", 0x00AA00),
            Map.entry("dark_aqua", 0x00AAAA), Map.entry("dark_red", 0xAA0000), Map.entry("dark_purple", 0xAA00AA),
            Map.entry("gold", 0xFFAA00), Map.entry("gray", 0xAAAAAA), Map.entry("grey", 0xAAAAAA),
            Map.entry("dark_gray", 0x555555), Map.entry("dark_grey", 0x555555), Map.entry("blue", 0x5555FF),
            Map.entry("green", 0x55FF55), Map.entry("aqua", 0x55FFFF), Map.entry("red", 0xFF5555),
            Map.entry("light_purple", 0xFF55FF), Map.entry("yellow", 0xFFFF55), Map.entry("white", 0xFFFFFF));

    private enum Decoration {
        BOLD, ITALIC, UNDERLINED, STRIKETHROUGH, OBFUSCATED;

        static Decoration byName(String name) {
            return switch (name) {
                case "bold", "b" -> BOLD;
                case "italic", "i", "em" -> ITALIC;
                case "underlined", "u" -> UNDERLINED;
                case "strikethrough", "st" -> STRIKETHROUGH;
                case "obfuscated", "obf" -> OBFUSCATED;
                default -> null;
            };
        }
    }

    private enum Kind { DECORATION, COLOR, GRADIENT, RAINBOW, TRANSITION, HIDDEN }

    /** An open tag. Gradient-like tags learn their extent, in visible characters, when they are closed. */
    private static final class Entry {

        private final Kind kind;
        private final String key;
        private final Decoration decoration;
        private final boolean enabled;
        private final int[] colors;
        private final boolean reversed;
        private final float phase;
        private final int start;
        private int end = -1;
        /** The tag as written in the source, so that it can be written again. */
        private String source = "";

        Entry(Kind kind, String key, Decoration decoration, boolean enabled, int[] colors, boolean reversed,
              float phase, int start) {
            this.kind = kind;
            this.key = key;
            this.decoration = decoration;
            this.enabled = enabled;
            this.colors = colors;
            this.reversed = reversed;
            this.phase = phase;
            this.start = start;
        }

        /** Whether the colors of this tag depend on its extent. */
        boolean isPalette() {
            return kind == Kind.GRADIENT || kind == Kind.RAINBOW || kind == Kind.TRANSITION;
        }

        /** The same tag opened again at {@code visible}. */
        Entry restartedAt(int visible) {
            Entry copy = new Entry(kind, key, decoration, enabled, colors, reversed, phase, visible);
            copy.source = source;
            return copy;
        }
    }

    /** A tag the reading consumed: where it lies in the source and the key it opens or closes. */
    record TagSpan(int start, int end, String key) {
    }

    /** A tag read from the source: its name, arguments and the index just after its closing bracket. */
    private record Tag(String name, List<String> args, boolean closing, boolean negated, int end) {
    }

    private final String source;
    private final String plain;
    private final int[] from;
    private final int[] to;
    private final Style[] styles;
    private final List<TagSpan> spans;
    private final List<Entry> open;

    private MarkupView(String source, String plain, int[] from, int[] to, Style[] styles, List<TagSpan> spans,
                       List<Entry> open) {
        this.source = source;
        this.plain = plain;
        this.from = from;
        this.to = to;
        this.styles = styles;
        this.spans = spans;
        this.open = open;
    }

    // ---------- Parsing ----------

    /**
     * Reads the source.
     *
     * @param source    MiniMessage text
     * @param multiline whether a line break tag is shown as a line break; otherwise it stays visible
     */
    static MarkupView parse(String source, boolean multiline) {
        Reading reading = new Reading();
        int i = 0;
        while (i < source.length()) {
            char c = source.charAt(i);
            if (c == '\\' && i + 1 < source.length() && isEscapable(source.charAt(i + 1))) {
                reading.show(source.charAt(i + 1), i, i + 2);
                i += 2;
                continue;
            }
            if (c == '<') {
                Tag tag = readTag(source, i);
                if (tag != null) {
                    int end = reading.takeTag(source, i, tag);
                    if (end >= 0) {
                        i = end;
                        continue;
                    }
                    if (multiline && !tag.closing() && isLineBreak(tag)) {
                        reading.show('\n', i, tag.end());
                        i = tag.end();
                        continue;
                    }
                }
            }
            reading.show(c, i, i + 1);
            i++;
        }
        return reading.finish(source);
    }

    /** The state of one {@link #parse} run. */
    private static final class Reading {

        private static final int INITIAL_CAPACITY = 32;

        private final StringBuilder plain = new StringBuilder();
        private final List<Entry[]> active = new ArrayList<>();
        private final List<Entry> stack = new ArrayList<>();
        private final List<Entry> everything = new ArrayList<>();
        private final List<TagSpan> spans = new ArrayList<>();
        private int[] froms = new int[INITIAL_CAPACITY];
        private int[] tos = new int[INITIAL_CAPACITY];
        private Entry[] snapshot = new Entry[0];
        private boolean stale;

        /**
         * Consumes the tag as markup if it closes or opens a tag this class understands.
         *
         * @return the index after the tag, or -1 when the tag stays visible as text
         */
        int takeTag(String source, int start, Tag tag) {
            if (tag.closing()) {
                if (!close(tag, stack, everything, plain.length())) {
                    return -1;
                }
                spans.add(new TagSpan(start, tag.end(), keyOf(tag.name())));
            } else {
                if (isLineBreak(tag)) {
                    return -1;
                }
                Entry entry = open(tag, plain.length());
                if (entry == null) {
                    return -1;
                }
                entry.source = source.substring(start, tag.end());
                spans.add(new TagSpan(start, tag.end(), entry.key));
                applyOpen(entry, tag, stack, everything);
            }
            stale = true;
            return tag.end();
        }

        /** Appends one visible character that came from {@code source[from, to)}. */
        void show(char shown, int from, int to) {
            if (stale) {
                snapshot = stack.toArray(new Entry[0]);
                stale = false;
            }
            int index = plain.length();
            if (index == froms.length) {
                froms = Arrays.copyOf(froms, index * 2);
                tos = Arrays.copyOf(tos, index * 2);
            }
            plain.append(shown);
            froms[index] = from;
            tos[index] = to;
            active.add(snapshot);
        }

        MarkupView finish(String source) {
            int total = plain.length();
            for (Entry entry : everything) {
                if (entry.end < 0) {
                    entry.end = total;
                }
            }
            Style[] styles = new Style[total];
            for (int k = 0; k < total; k++) {
                styles[k] = styleOf(active.get(k), k);
            }
            return new MarkupView(source, plain.toString(), Arrays.copyOf(froms, total), Arrays.copyOf(tos, total),
                    styles, List.copyOf(spans), List.copyOf(stack));
        }
    }

    private static boolean isLineBreak(Tag tag) {
        return tag.args().isEmpty() && (tag.name().equals(LINE_BREAK_TAG) || tag.name().equals(NEWLINE_TAG));
    }

    private static boolean isEscapable(char c) {
        return c == '<' || c == '\\';
    }

    /**
     * Reads a tag that starts at {@code start}, honouring quotes. Returns null when the characters there are not
     * a tag: no closing bracket, a second opening bracket first, or no name.
     */
    private static Tag readTag(String source, int start) {
        int i = start + 1;
        boolean closing = false;
        if (i < source.length() && source.charAt(i) == '/') {
            closing = true;
            i++;
        }
        boolean negated = false;
        if (i < source.length() && source.charAt(i) == '!') {
            negated = true;
            i++;
        }
        List<String> parts = new ArrayList<>();
        StringBuilder part = new StringBuilder();
        char quote = 0;
        int limit = Math.min(source.length(), start + MAX_TAG_LENGTH);
        while (i < limit) {
            char c = source.charAt(i);
            if (quote != 0) {
                if (c == '\\' && i + 1 < source.length()) {
                    part.append(source.charAt(i + 1));
                    i += 2;
                    continue;
                }
                if (c == quote) {
                    quote = 0;
                } else {
                    part.append(c);
                }
            } else if (c == '\'' || c == '"') {
                quote = c;
            } else if (c == '<') {
                return null;
            } else if (c == ':') {
                parts.add(part.toString());
                part.setLength(0);
            } else if (c == '>') {
                parts.add(part.toString());
                return finishTag(parts, closing, negated, i + 1);
            } else {
                part.append(c);
            }
            i++;
        }
        return null;
    }

    /** Builds the tag from its colon-separated parts, or returns null when it has no valid name. */
    private static @Nullable Tag finishTag(List<String> parts, boolean closing, boolean negated, int end) {
        String name = parts.get(0).toLowerCase(Locale.ROOT);
        if (name.isEmpty() || !isNameValid(name)) {
            return null;
        }
        return new Tag(name, List.copyOf(parts.subList(1, parts.size())), closing, negated, end);
    }

    private static boolean isNameValid(String name) {
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (!(Character.isLetterOrDigit(c) || c == '_' || c == '#' || c == '.' || c == '-')) {
                return false;
            }
        }
        return true;
    }

    /**
     * Closes the matching open tag and nothing else; returns false when none matches. This is the server's reading
     * too: a closing tag whose tag has others open above it is rewritten there to close and open those again. A
     * gradient-like tag above starts anew at this point, so it gets a new entry that begins here.
     */
    private static boolean close(Tag tag, List<Entry> stack, List<Entry> everything, int visible) {
        String key = keyOf(tag.name());
        for (int i = stack.size() - 1; i >= 0; i--) {
            if (!stack.get(i).key.equals(key)) {
                continue;
            }
            stack.get(i).end = visible;
            stack.remove(i);
            for (int k = i; k < stack.size(); k++) {
                Entry above = stack.get(k);
                if (above.isPalette()) {
                    above.end = visible;
                    Entry restarted = above.restartedAt(visible);
                    stack.set(k, restarted);
                    everything.add(restarted);
                }
            }
            return true;
        }
        return false;
    }

    /** The name under which a tag is closed: every color tag is closed alike, a decoration by its own name. */
    private static String keyOf(String name) {
        Decoration decoration = Decoration.byName(name);
        if (decoration != null) {
            return decoration.name();
        }
        if (COLORS.containsKey(name) || name.startsWith("#") || name.equals("color") || name.equals("colour")
                || name.equals("c")) {
            return Kind.COLOR.name();
        }
        return name;
    }

    /** Builds the entry of an opening tag, or returns null when the tag is not one this class understands. */
    private static Entry open(Tag tag, int visible) {
        String name = tag.name();
        Decoration decoration = Decoration.byName(name);
        if (decoration != null) {
            return tag.args().isEmpty()
                    ? new Entry(Kind.DECORATION, decoration.name(), decoration, !tag.negated(), null, false, 0f,
                            visible)
                    : null;
        }
        if (tag.negated()) {
            return null;
        }
        int color = parseColor(name);
        if (color >= 0 && tag.args().isEmpty()) {
            return color(color, visible);
        }
        return switch (name) {
            case "color", "colour", "c" -> {
                int value = tag.args().size() == 1 ? parseColor(tag.args().get(0)) : -1;
                yield value < 0 ? null : color(value, visible);
            }
            case "gradient" -> palette(Kind.GRADIENT, name, tag, visible);
            case "transition" -> palette(Kind.TRANSITION, name, tag, visible);
            case "rainbow" -> rainbow(tag, visible);
            case "reset" -> tag.args().isEmpty() ? hidden(name, visible) : null;
            case "font", "shadow" -> hidden(name, visible);
            default -> null;
        };
    }

    private static Entry hidden(String name, int visible) {
        return new Entry(Kind.HIDDEN, name, null, false, null, false, 0f, visible);
    }

    private static void applyOpen(Entry entry, Tag tag, List<Entry> stack, List<Entry> everything) {
        if (tag.name().equals("reset")) {
            for (Entry open : stack) {
                open.end = entry.start;
            }
            stack.clear();
            return;
        }
        if (stack.size() < MAX_STACK) {
            stack.add(entry);
            everything.add(entry);
        }
    }

    private static Entry color(int rgb, int visible) {
        return new Entry(Kind.COLOR, Kind.COLOR.name(), null, true, new int[] {rgb}, false, 0f, visible);
    }

    private static Entry palette(Kind kind, String name, Tag tag, int visible) {
        List<Integer> colors = new ArrayList<>();
        float phase = 0f;
        for (String arg : tag.args()) {
            int value = parseColor(arg);
            if (value >= 0) {
                colors.add(value);
            } else if (isNumber(arg)) {
                phase = Float.parseFloat(arg);
            } else {
                return null;
            }
        }
        if (colors.isEmpty()) {
            colors.add(WHITE);
            colors.add(DEFAULT_GRADIENT_END);
        }
        return new Entry(kind, name, null, true, colors.stream().mapToInt(Integer::intValue).toArray(), false,
                phase, visible);
    }

    private static Entry rainbow(Tag tag, int visible) {
        boolean reversed = false;
        for (String arg : tag.args()) {
            if (arg.equals("!")) {
                reversed = true;
            } else if (!isNumber(arg)) {
                return null;
            }
        }
        return new Entry(Kind.RAINBOW, "rainbow", null, true, null, reversed, 0f, visible);
    }

    private static boolean isNumber(String text) {
        try {
            Float.parseFloat(text);
            return true;
        } catch (NumberFormatException ex) {
            // Not a number: the tag then has an argument this class does not understand.
            return false;
        }
    }

    /** Returns {@code 0xRRGGBB} for {@code #rrggbb} or a color name, or -1. */
    private static int parseColor(String text) {
        String name = text.toLowerCase(Locale.ROOT);
        if (name.length() == HEX_LENGTH + 1 && name.charAt(0) == '#') {
            try {
                return Integer.parseInt(name.substring(1), HEX_RADIX);
            } catch (NumberFormatException ex) {
                // Not hexadecimal digits: it is not a color.
                return -1;
            }
        }
        Integer named = COLORS.get(name);
        return named == null ? -1 : named;
    }

    // ---------- Styling ----------

    private static Style styleOf(Entry[] entries, int index) {
        int color = -1;
        Boolean bold = null;
        Boolean italic = null;
        Boolean underlined = null;
        Boolean strikethrough = null;
        Boolean obfuscated = null;
        for (Entry entry : entries) {
            switch (entry.kind) {
                case COLOR, GRADIENT, RAINBOW, TRANSITION -> color = colorAt(entry, index);
                case DECORATION -> {
                    switch (entry.decoration) {
                        case BOLD -> bold = entry.enabled;
                        case ITALIC -> italic = entry.enabled;
                        case UNDERLINED -> underlined = entry.enabled;
                        case STRIKETHROUGH -> strikethrough = entry.enabled;
                        case OBFUSCATED -> obfuscated = entry.enabled;
                    }
                }
                case HIDDEN -> {
                    // Tags such as font or shadow do not change how the text looks here.
                }
            }
        }
        Style style = Style.EMPTY;
        if (color >= 0) {
            style = style.withColor(color);
        }
        return style.withBold(bold).withItalic(italic).withUnderline(underlined)
                .withStrikethrough(strikethrough).withObfuscated(obfuscated);
    }

    private static int colorAt(Entry entry, int index) {
        int length = Math.max(1, entry.end - entry.start);
        float position = length == 1 ? 0f : (index - entry.start) / (float) (length - 1);
        if (entry.kind == Kind.RAINBOW) {
            float hue = (index - entry.start) / (float) length;
            return Hsv.toRgb(entry.reversed ? 1f - hue : hue, 1f, 1f);
        }
        if (entry.kind == Kind.TRANSITION) {
            return along(entry.colors, entry.phase);
        }
        return along(entry.colors, position);
    }

    /** The color at {@code position} (0 to 1) along evenly spaced colors. */
    private static int along(int[] colors, float position) {
        if (colors.length == 1) {
            return colors[0];
        }
        float scaled = Math.max(0f, Math.min(1f, position)) * (colors.length - 1);
        int segment = Math.min((int) scaled, colors.length - 2);
        float fraction = scaled - segment;
        int a = colors[segment];
        int b = colors[segment + 1];
        return mix(a, b, fraction, RED_SHIFT) << RED_SHIFT | mix(a, b, fraction, GREEN_SHIFT) << GREEN_SHIFT
                | mix(a, b, fraction, 0);
    }

    private static int mix(int a, int b, float fraction, int shift) {
        int from = a >> shift & CHANNEL_MASK;
        int to = b >> shift & CHANNEL_MASK;
        return Math.round(from + fraction * (to - from));
    }

    // ---------- Reading ----------

    /** Returns the source text. */
    String source() {
        return source;
    }

    /** Returns the visible text. */
    String plain() {
        return plain;
    }

    /** Returns the tags the reading consumed, in source order. */
    List<TagSpan> tags() {
        return spans;
    }

    /** Returns the tags still open at the end of the source as written, outermost first. */
    List<String> openTags() {
        return open.stream().map(entry -> entry.source).toList();
    }

    /** Returns the tags of one key (a decoration's name, for example {@code BOLD}) still open at the end. */
    List<String> openTags(String key) {
        return open.stream().filter(entry -> entry.key.equals(key)).map(entry -> entry.source).toList();
    }

    /** Returns the style of a visible character. */
    Style style(int index) {
        return styles[index];
    }

    /** Returns the source index where a visible character starts. */
    int sourceStart(int index) {
        return from[index];
    }

    /** Returns the visible position of a source position: the number of visible characters that start before it. */
    int visibleAt(int sourcePosition) {
        int count = 0;
        while (count < from.length && from[count] < sourcePosition) {
            count++;
        }
        return count;
    }

    /**
     * Returns where in the source a visible position is: right after the character before it, so that new text
     * takes that character's style; at the very start, in front of the first character but after the tags before
     * it, which is the style of that character.
     */
    int insertionPoint(int visible) {
        if (visible > 0) {
            return to[visible - 1];
        }
        return plain.isEmpty() ? source.length() : from[0];
    }

    /** Returns the source range that covers visible characters {@code [start, end)}: tags between them included. */
    int[] sourceRange(int start, int end) {
        if (start >= end) {
            int point = insertionPoint(start);
            return new int[] {point, point};
        }
        return new int[] {from[start], to[end - 1]};
    }

    // ---------- Editing ----------

    /**
     * Replaces visible characters {@code [start, end)} with text. Only the characters themselves are removed from
     * the source: the tags between them stay, so that the formatting around an edit survives it.
     *
     * @param multiline whether line breaks are kept; otherwise they become spaces
     * @return the new source and the visible position after the inserted text
     */
    Edit replace(int start, int end, String text, boolean multiline) {
        StringBuilder result = new StringBuilder(source);
        int point = insertionPoint(start);
        for (int k = end - 1; k >= start; k--) {
            result.delete(from[k], to[k]);
        }
        result.insert(point, escape(text, multiline));
        return new Edit(withoutEmptyPairs(result.toString()), start + visibleLength(text));
    }

    /** Drops tags that enclose nothing, which deleting their text leaves behind. */
    static String withoutEmptyPairs(String text) {
        String current = text;
        String next = EMPTY_PAIR.matcher(current).replaceAll("");
        while (!next.equals(current)) {
            current = next;
            next = EMPTY_PAIR.matcher(current).replaceAll("");
        }
        return current;
    }

    private static String escape(String text, boolean multiline) {
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '<' || c == '\\') {
                out.append('\\').append(c);
            } else if (c == '\n') {
                out.append(multiline ? '\n' : ' ');
            } else if (c >= ' ' && c != '\u007F') {
                out.append(c);
            }
        }
        return out.toString();
    }

    private static int visibleLength(String text) {
        int count = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\n' || c >= ' ' && c != '\u007F') {
                count++;
            }
        }
        return count;
    }
}
