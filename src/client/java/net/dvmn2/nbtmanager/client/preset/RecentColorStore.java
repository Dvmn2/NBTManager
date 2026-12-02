package net.dvmn2.nbtmanager.client.preset;

import net.dvmn2.nbtmanager.client.NBTManagerConfig;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The recent colors of the Lore tab: {@link NBTManagerConfig#RECENT_SLOTS} slots, newest first. A pinned slot keeps
 * its color and is skipped when a new color is remembered. Every change is written to disk at once.
 * Client thread only.
 */
public final class RecentColorStore {

    private RecentColorStore() {
    }

    /** Returns a copy of the slot colors; {@link NBTManagerConfig#NO_COLOR} marks an empty slot. */
    public static int[] colors() {
        return Arrays.copyOf(NBTManagerConfig.get().recentColors, NBTManagerConfig.RECENT_SLOTS);
    }

    /** Returns a copy of the pin flags, one per slot. */
    public static boolean[] pinned() {
        return Arrays.copyOf(NBTManagerConfig.get().pinnedColors, NBTManagerConfig.RECENT_SLOTS);
    }

    /**
     * Puts a color into the first free slot and moves the colors of the unpinned slots one place on. A color that is
     * already in an unpinned slot only moves to the front; a color that is in a pinned slot is left where it is.
     *
     * @param rgb the color as {@code 0xRRGGBB}
     */
    public static void remember(int rgb) {
        NBTManagerConfig config = NBTManagerConfig.get();
        List<Integer> free = new ArrayList<>();
        List<Integer> values = new ArrayList<>();
        for (int i = 0; i < NBTManagerConfig.RECENT_SLOTS; i++) {
            if (config.pinnedColors[i]) {
                if (config.recentColors[i] == rgb) {
                    return;
                }
                continue;
            }
            free.add(i);
            if (config.recentColors[i] != NBTManagerConfig.NO_COLOR && config.recentColors[i] != rgb) {
                values.add(config.recentColors[i]);
            }
        }
        if (free.isEmpty()) {
            return;
        }
        values.add(0, rgb);
        for (int i = 0; i < free.size(); i++) {
            config.recentColors[free.get(i)] = i < values.size() ? values.get(i) : NBTManagerConfig.NO_COLOR;
        }
        NBTManagerConfig.save();
    }

    /**
     * Replaces all slots, as edited on the settings screen. A pinned slot without a color is unpinned.
     *
     * @param colors the slot colors, {@link NBTManagerConfig#RECENT_SLOTS} entries
     * @param pinned the pin flags, {@link NBTManagerConfig#RECENT_SLOTS} entries
     */
    public static void replace(int[] colors, boolean[] pinned) {
        NBTManagerConfig config = NBTManagerConfig.get();
        for (int i = 0; i < NBTManagerConfig.RECENT_SLOTS; i++) {
            config.recentColors[i] = colors[i];
            config.pinnedColors[i] = pinned[i] && colors[i] != NBTManagerConfig.NO_COLOR;
        }
        NBTManagerConfig.save();
    }
}
