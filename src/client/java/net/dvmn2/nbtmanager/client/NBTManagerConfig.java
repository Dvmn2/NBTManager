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
import java.util.List;

/**
 * Player-side settings stored in {@code config/nbtmanager.json}.
 *
 * <p>Loaded lazily on first use; a missing or unreadable file yields the defaults. Values are clamped to
 * the allowed set after loading.
 */
public final class NBTManagerConfig {

    /** Modifier keys that, held while left-clicking an item, open the editor. */
    public static final List<String> MODIFIERS = List.of("alt", "ctrl", "shift");

    private static final Logger LOGGER = LoggerFactory.getLogger("nbtmanager");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "nbtmanager.json";
    private static final String DEFAULT_MODIFIER = "alt";

    private static NBTManagerConfig instance;

    /** Master switch; when false the mod never intercepts a click. */
    public boolean enabled = true;

    /** One of {@link #MODIFIERS}. */
    public String modifier = DEFAULT_MODIFIER;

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
        NBTManagerConfig config = loaded == null ? new NBTManagerConfig() : loaded;
        if (config.modifier == null || !MODIFIERS.contains(config.modifier)) {
            config.modifier = DEFAULT_MODIFIER;
        }
        return config;
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
    }
}
