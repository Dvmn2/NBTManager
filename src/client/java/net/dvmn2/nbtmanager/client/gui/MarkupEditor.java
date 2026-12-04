package net.dvmn2.nbtmanager.client.gui;

import net.minecraft.text.Style;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Edits that act on a selection of MiniMessage source and need to understand the tags around it: taking a
 * decoration off a part of text that has it, and resetting the formatting of a part of text. Pure functions;
 * client thread only.
 *
 * <p>Positions are positions in the source. A selection that cuts into a tag counts only the visible characters
 * it holds, and the tags between and around those characters are the ones that are changed.
 */
public final class MarkupEditor {

    /** A new source and the position in it where the cursor goes. */
    public record Edit(String source, int cursor) {
    }

    private static final String RESET_TAG = "<reset>";

    private MarkupEditor() {
    }

    /**
     * Applies a flag to a selection in the way that suits the flag: a decoration that the whole selection already
     * has is taken off it, and {@link MarkupFlag#RESET} resets only the selection.
     *
     * @param flag      the flag of the pressed button
     * @param source    the MiniMessage source
     * @param start     start of the selection, in the source
     * @param end       end of the selection, in the source
     * @param multiline whether a line break tag is a line break
     * @return the edit, or null when the flag has nothing special to do here and should be inserted as a tag pair
     */
    public static @Nullable Edit apply(MarkupFlag flag, String source, int start, int end, boolean multiline) {
        return switch (flag) {
            case BOLD, ITALIC, UNDERLINED, STRIKETHROUGH, OBFUSCATED -> removeDecoration(flag, source, start, end,
                    multiline);
            case RESET -> resetRange(source, start, end, multiline);
            default -> null;
        };
    }

    /**
     * Takes a decoration off the selection when every visible character of it has the decoration. The tag is
     * closed in front of the selection and opened again behind it, so the text around keeps its decoration.
     */
    private static @Nullable Edit removeDecoration(MarkupFlag flag, String source, int start, int end,
                                                   boolean multiline) {
        MarkupView view = MarkupView.parse(source, multiline);
        int first = view.visibleAt(start);
        int last = view.visibleAt(end);
        if (!isEveryCharacterStyled(view, first, last, flag)) {
            return null;
        }
        String key = flag.name();
        int from = view.sourceStart(first);
        int to = view.sourceRange(first, last)[1];
        List<String> openBefore = MarkupView.parse(source.substring(0, from), multiline).openTags(key);
        List<String> openAfter = MarkupView.parse(source.substring(0, to), multiline).openTags(key);
        StringBuilder result = new StringBuilder(source.substring(0, from));
        for (int i = 0; i < openBefore.size(); i++) {
            result.append(flag.close());
        }
        result.append(withoutTags(source, view, from, to, key));
        openAfter.forEach(result::append);
        result.append(source, to, source.length());
        return finish(result.toString(), last, multiline);
    }

    /**
     * Resets the formatting of the selection only: {@code <reset>} goes in front of it and the tags that were open
     * behind it are opened again, so the text after the selection looks as it did. Tags inside the selection are
     * dropped, because they would style it again. Nothing is opened again when no visible text follows.
     */
    private static @Nullable Edit resetRange(String source, int start, int end, boolean multiline) {
        MarkupView view = MarkupView.parse(source, multiline);
        int first = view.visibleAt(start);
        int last = view.visibleAt(end);
        if (first >= last) {
            return null;
        }
        int from = view.sourceStart(first);
        int to = view.sourceRange(first, last)[1];
        StringBuilder result = new StringBuilder(source.substring(0, from)).append(RESET_TAG)
                .append(withoutTags(source, view, from, to, null));
        // A closing tag behind the selection would find nothing to close after the reset and show as text.
        if (last < view.plain().length()) {
            MarkupView.parse(source.substring(0, to), multiline).openTags().forEach(result::append);
            result.append(source, to, source.length());
        }
        return finish(result.toString(), last, multiline);
    }

    private static boolean isEveryCharacterStyled(MarkupView view, int first, int last, MarkupFlag flag) {
        boolean any = false;
        for (int i = first; i < last; i++) {
            if (view.plain().charAt(i) == '\n') {
                continue;
            }
            if (!hasDecoration(view.style(i), flag)) {
                return false;
            }
            any = true;
        }
        return any;
    }

    private static boolean hasDecoration(Style style, MarkupFlag flag) {
        return switch (flag) {
            case BOLD -> style.isBold();
            case ITALIC -> style.isItalic();
            case UNDERLINED -> style.isUnderlined();
            case STRIKETHROUGH -> style.isStrikethrough();
            case OBFUSCATED -> style.isObfuscated();
            default -> false;
        };
    }

    /**
     * Returns the source range {@code [from, to)} without the tags the reading consumed in it; only those of
     * {@code key} when it is not null. Text that merely looks like a tag is not a tag and stays.
     */
    private static String withoutTags(String source, MarkupView view, int from, int to, @Nullable String key) {
        StringBuilder result = new StringBuilder();
        int position = from;
        for (MarkupView.TagSpan span : view.tags()) {
            if (span.start() < from || span.end() > to || key != null && !key.equals(span.key())) {
                continue;
            }
            result.append(source, position, span.start());
            position = span.end();
        }
        return result.append(source, position, to).toString();
    }

    /** Cleans up tags that enclose nothing and puts the cursor behind the {@code visible} first characters. */
    private static Edit finish(String source, int visible, boolean multiline) {
        String cleaned = MarkupView.withoutEmptyPairs(source);
        MarkupView view = MarkupView.parse(cleaned, multiline);
        return new Edit(cleaned, view.insertionPoint(Math.min(visible, view.plain().length())));
    }
}
