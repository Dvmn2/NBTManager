package net.dvmn2.nbtmanager.client.network;

/** Editor tabs. The bit position is part of the plugin-mod protocol; never reorder. */
public enum Tab {
    GENERAL(0, "general"),
    LORE(1, "lore"),
    ENCHANTMENTS(2, "enchantments"),
    ATTRIBUTES(3, "attributes"),
    TOOLTIP(4, "tooltip"),
    DATA(5, "data"),
    SPECIAL(6, "special"),
    EQUIPMENT(7, "equipment"),
    FOOD(8, "food"),
    WEAPON(9, "weapon"),
    MATERIAL(10, "material");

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

    /** Returns the mask with the bit of every tab. */
    public static int getAllMask() {
        int mask = 0;
        for (Tab tab : values()) {
            mask |= tab.getMask();
        }
        return mask;
    }

    /** Returns true if this tab's bit is set in the mask. */
    public boolean isIn(int mask) {
        return (mask & getMask()) != 0;
    }
}
