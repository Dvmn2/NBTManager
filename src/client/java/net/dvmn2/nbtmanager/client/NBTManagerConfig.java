package net.dvmn2.nbtmanager.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Player-side settings stored in {@code config/nbtmanager.json}.
 *
 * <p>Loaded lazily on first use; a missing or unreadable file yields the defaults. Unknown fields, such as the
 * {@code modifier} key of versions before 1.1.0, are ignored and dropped on the next save.
 */
public final class NBTManagerConfig {

    private static final Logger LOGGER = LoggerFactory.getLogger("nbtmanager");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "nbtmanager.json";

    /** The most presets that are kept; the rest of a longer list is dropped on load. */
    public static final int MAX_PRESETS = 64;
    /** The longest preset name in characters. */
    public static final int MAX_PRESET_NAME_LENGTH = 32;
    /** The longest preset text in characters. */
    public static final int MAX_PRESET_TEXT_LENGTH = 4096;
    /** The number of recent color slots on the Lore tab. */
    public static final int RECENT_SLOTS = 5;
    /** The value of an empty recent color slot. */
    public static final int NO_COLOR = -1;
    private static final int RGB_MASK = 0xFFFFFF;

    /**
     * A saved piece of markup text.
     *
     * @param name the unique, case-insensitive name
     * @param text the MiniMessage text, possibly with line breaks
     */
    public record Preset(String name, String text) {
    }

    private static NBTManagerConfig instance;

    /** Master switch; when false the mod never intercepts a key press. */
    public boolean enabled = true;

    /** Saved text presets in the order they were created; edit only through {@code PresetStore}. */
    public List<Preset> presets = new ArrayList<>();

    /** Recent colors as {@code 0xRRGGBB}, {@link #NO_COLOR} for an empty slot; edit via {@code RecentColorStore}. */
    public int[] recentColors = emptyColors();

    /** Per slot: true if the slot keeps its color instead of taking new ones; edit only through the store. */
    public boolean[] pinnedColors = new boolean[RECENT_SLOTS];

    /** Returns the loaded configuration. */
    public static synchronized NBTManagerConfig get() {
        if (instance == null) {
            instance = load();
        }
        return instance;
    }

    /** Writes the current configuration to disk. */
    public static synchronized void save() {
        Path target = path();
        Path temporary = target.resolveSibling(FILE_NAME + ".tmp");
        try {
            Files.createDirectories(target.getParent());
            try (Writer writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                GSON.toJson(get(), writer);
            }
            try {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            LOGGER.warn("Could not save {}", target, ex);
        }
    }

    private static NBTManagerConfig load() {
        Path file = path();
        NBTManagerConfig loaded = null;
        if (Files.isRegularFile(file)) {
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                loaded = GSON.fromJson(reader, NBTManagerConfig.class);
            } catch (IOException | JsonParseException ex) {
                LOGGER.warn("Could not read {}; using defaults", file, ex);
            }
        }
        if (loaded == null) {
            return new NBTManagerConfig();
        }
        loaded.sanitizePresets();
        loaded.sanitizeColors();
        return loaded;
    }

    /** Drops unusable presets and clamps the list to the allowed limits. */
    private void sanitizePresets() {
        Map<String, Preset> unique = new LinkedHashMap<>();
        if (presets != null) {
            for (Preset preset : presets) {
                if (preset == null || preset.name() == null || preset.text() == null) {
                    continue;
                }
                String name = preset.name().trim();
                if (name.isEmpty() || name.length() > MAX_PRESET_NAME_LENGTH
                        || preset.text().isEmpty() || preset.text().length() > MAX_PRESET_TEXT_LENGTH) {
                    continue;
                }
                unique.putIfAbsent(name.toLowerCase(Locale.ROOT), new Preset(name, preset.text()));
            }
        }
        presets = new ArrayList<>(unique.values().stream().limit(MAX_PRESETS).toList());
    }

    /** Brings the recent colors to exactly {@link #RECENT_SLOTS} valid slots; a pinned slot needs a color. */
    private void sanitizeColors() {
        int[] colors = emptyColors();
        boolean[] pinned = new boolean[RECENT_SLOTS];
        for (int i = 0; i < RECENT_SLOTS; i++) {
            if (recentColors != null && i < recentColors.length && recentColors[i] >= 0
                    && recentColors[i] <= RGB_MASK) {
                colors[i] = recentColors[i];
            }
            pinned[i] = pinnedColors != null && i < pinnedColors.length && pinnedColors[i]
                    && colors[i] != NO_COLOR;
        }
        recentColors = colors;
        pinnedColors = pinned;
    }

    private static int[] emptyColors() {
        int[] colors = new int[RECENT_SLOTS];
        Arrays.fill(colors, NO_COLOR);
        return colors;
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
    }
}
