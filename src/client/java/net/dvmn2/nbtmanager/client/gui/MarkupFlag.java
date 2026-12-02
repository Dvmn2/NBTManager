package net.dvmn2.nbtmanager.client.gui;

import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.jetbrains.annotations.Nullable;

/**
 * A MiniMessage tag the Lore tab can insert. Tags with arguments come with a working default that the player edits
 * in place.
 */
public enum MarkupFlag {
    BOLD("bold", "<bold>", "</bold>"),
    ITALIC("italic", "<italic>", "</italic>"),
    UNDERLINED("underlined", "<underlined>", "</underlined>"),
    STRIKETHROUGH("strikethrough", "<strikethrough>", "</strikethrough>"),
    OBFUSCATED("obfuscated", "<obfuscated>", "</obfuscated>"),
    RESET("reset", "<reset>", null),
    LINE_BREAK("line_break", "<br>", null),
    GRADIENT("gradient", "<gradient:#ff0000:#0000ff>", "</gradient>"),
    RAINBOW("rainbow", "<rainbow>", "</rainbow>"),
    TRANSITION("transition", "<transition:#ff0000:#0000ff:0.5>", "</transition>"),
    FONT("font", "<font:minecraft:default>", "</font>"),
    SHADOW("shadow", "<shadow:#000000ff>", "</shadow>");

    private final String key;
    private final String open;
    private final @Nullable String close;

    MarkupFlag(String key, String open, @Nullable String close) {
        this.key = key;
        this.open = open;
        this.close = close;
    }

    /** Returns the opening tag. */
    public String open() {
        return open;
    }

    /** Returns the closing tag, or null for a tag that is never closed. */
    public @Nullable String close() {
        return close;
    }

    /** Returns the translated name of the tag. */
    public Text label() {
        return Text.translatable("nbtmanager.markup." + key);
    }

    /** Returns the picker row: the translated name and the tag in gray. */
    public PickerScreen.Entry<MarkupFlag> toEntry() {
        Text name = label();
        Text label = Text.empty().append(name).append(Text.literal("  " + open).formatted(Formatting.GRAY));
        return new PickerScreen.Entry<>(this, label, name.getString() + " " + open);
    }
}
