package net.dvmn2.nbtmanager.client.network;

/** Editor tabs. The bit position is part of the plugin-mod protocol; never reorder. */
public enum Tab {
    GENERAL(0, "general"),
    LORE(1, "lore"),
    ENCHANTMENTS(2, "enchantments"),
    ATTRIBUTES(3, "attributes"),
    TOOLTIP(4, "tooltip"),
    DATA(5, "data");

    private final int bit;
    private final String name;

    Tab(int bit, String name) {
        this.bit = bit;
        this.name = name;
    }

    public int getMask() {
        return 1 << bit;
    }

    public String getTranslationKey() {
        return "nbtmanager.tab." + name;
    }

    /** Returns true if this tab's bit is set in the mask. */
    public boolean isIn(int mask) {
        return (mask & getMask()) != 0;
    }
}
