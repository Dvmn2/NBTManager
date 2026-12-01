package net.dvmn2.nbtmanager.client.preset;

import net.dvmn2.nbtmanager.client.NBTManagerConfig;
import net.dvmn2.nbtmanager.client.NBTManagerConfig.Preset;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Saves, lists and deletes text presets in the player's config. Every change is written to disk at once.
 * Client thread only.
 */
public final class PresetStore {

    /** The outcome of {@link #save}. */
    public enum SaveResult {
        /** The preset was stored, replacing one with the same name if there was one. */
        SAVED,
        /** There is no text to store. */
        EMPTY_TEXT,
        /** The name is blank or longer than {@link NBTManagerConfig#MAX_PRESET_NAME_LENGTH}. */
        INVALID_NAME,
        /** The text is longer than {@link NBTManagerConfig#MAX_PRESET_TEXT_LENGTH}. */
        TOO_LONG,
        /** A new name would exceed {@link NBTManagerConfig#MAX_PRESETS}. */
        LIMIT_REACHED
    }

    private PresetStore() {
    }

    /** Returns a copy of the presets sorted by name. */
    public static List<Preset> list() {
        return NBTManagerConfig.get().presets.stream()
                .sorted(Comparator.comparing((Preset preset) -> preset.name().toLowerCase(Locale.ROOT)))
                .toList();
    }

    /** Stores {@code text} under {@code rawName}; a preset with the same name (ignoring case) is replaced. */
    public static SaveResult save(String rawName, String text) {
        String name = rawName.trim();
        if (text.isEmpty()) {
            return SaveResult.EMPTY_TEXT;
        }
        if (name.isEmpty() || name.length() > NBTManagerConfig.MAX_PRESET_NAME_LENGTH) {
            return SaveResult.INVALID_NAME;
        }
        if (text.length() > NBTManagerConfig.MAX_PRESET_TEXT_LENGTH) {
            return SaveResult.TOO_LONG;
        }
        List<Preset> presets = NBTManagerConfig.get().presets;
        int index = indexOf(presets, name);
        if (index < 0 && presets.size() >= NBTManagerConfig.MAX_PRESETS) {
            return SaveResult.LIMIT_REACHED;
        }
        Preset preset = new Preset(name, text);
        if (index < 0) {
            presets.add(preset);
        } else {
            presets.set(index, preset);
        }
        NBTManagerConfig.save();
        return SaveResult.SAVED;
    }

    /** Deletes the preset with the given name (ignoring case); does nothing if there is none. */
    public static void delete(String name) {
        List<Preset> presets = NBTManagerConfig.get().presets;
        int index = indexOf(presets, name);
        if (index >= 0) {
            presets.remove(index);
            NBTManagerConfig.save();
        }
    }

    private static int indexOf(List<Preset> presets, String name) {
        for (int i = 0; i < presets.size(); i++) {
            if (presets.get(i).name().equalsIgnoreCase(name)) {
                return i;
            }
        }
        return -1;
    }
}
