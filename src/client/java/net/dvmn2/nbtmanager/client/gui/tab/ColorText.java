package net.dvmn2.nbtmanager.client.gui.tab;

import java.util.regex.Pattern;

/** Checks the text of a comma separated list of hex colors. */
final class ColorText {

    /** Number of hex digits of one color. */
    static final int HEX_LENGTH = 6;

    private static final Pattern LIST = Pattern.compile("\\s*(#?[0-9a-fA-F]{1,6}\\s*(,\\s*#?[0-9a-fA-F]{1,6}\\s*)*)?");

    private ColorText() {
    }

    /** Returns true if the text is empty or a comma separated list of hex colors. */
    static boolean isList(String text) {
        return LIST.matcher(text).matches();
    }
}
