package net.dvmn2.nbtmanager.client.gui.tab;

import net.dvmn2.nbtmanager.client.gui.ColorPickerScreen;
import net.dvmn2.nbtmanager.client.gui.EditorScreen;
import net.dvmn2.nbtmanager.client.gui.RegistryIds;
import net.dvmn2.nbtmanager.client.network.EffectEntry;
import net.dvmn2.nbtmanager.client.network.ItemData;
import net.dvmn2.nbtmanager.client.network.ItemPayload;
import net.dvmn2.nbtmanager.client.network.NBTManagerProtocol;
import net.dvmn2.nbtmanager.client.network.SpecialData;
import net.dvmn2.nbtmanager.client.network.Tab;
import net.dvmn2.nbtmanager.client.state.NBTManagerState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * Edits the properties that only some item types have: potions, suspicious stew, written books, heads, compasses,
 * goat horns, axolotl and tropical fish buckets, fireworks, banners and shields. Only the parts of the item at hand
 * are shown.
 */
public final class SpecialTab extends EffectListTab {

    private static final List<String> GENERATIONS = List.of("", "original", "copy_of_original", "copy_of_copy",
            "tattered");
    private static final List<String> AXOLOTL_VARIANTS = List.of("", "lucy", "wild", "gold", "cyan", "blue");
    private static final List<String> FISH_PATTERNS = List.of("", "kob", "sunstreak", "snooper", "dasher", "brinely",
            "spotty", "flopper", "stripey", "glitter", "blockfish", "betty", "clayfish");
    private static final List<String> DYE_COLORS = List.of("", "white", "orange", "magenta", "light_blue", "yellow",
            "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black");
    private static final int MAX_BOOK_TITLE = 32;
    private static final int MAX_BOOK_AUTHOR = 64;
    private static final int MAX_FIREWORK_POWER = 127;
    private static final int MAX_COORDINATE = 30_000_000;
    private static final int NUMBER_FIELD_WIDTH = 90;
    private static final int NUMBER_FIELD_LENGTH = 9;
    private static final int POWER_FIELD_WIDTH = 50;
    private static final int POWER_FIELD_LENGTH = 3;
    private static final int ADD_BUTTON_WIDTH = 160;
    private static final int POSITION_BUTTON_WIDTH = 200;
    private static final int OWNER_LENGTH = 36;
    private static final String PICKER_LABEL = "...";
    private static final Pattern POWER = Pattern.compile("\\d{0,3}");
    private static final Pattern COORDINATE = Pattern.compile("-?\\d{0,9}");
    private static final Pattern UUID_TEXT = Pattern.compile(
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");
    private static final Pattern PLAYER_NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");

    /** Mutable draft of one banner pattern. */
    private static final class PatternDraft {
        private String pattern;
        private int color;

        private PatternDraft(String pattern, int color) {
            this.pattern = pattern;
            this.color = color;
        }
    }

    private final SpecialData original;
    private final List<EffectDraft> potionEffects = new ArrayList<>();
    private final List<EffectDraft> stewEffects = new ArrayList<>();
    private final List<ExplosionDraft> rocketExplosions = new ArrayList<>();
    private final List<PatternDraft> patterns = new ArrayList<>();
    private ExplosionDraft starExplosion = ExplosionDraft.blank();
    private boolean starHasExplosion;
    private String potionType = "";
    private String bookTitle = "";
    private String bookAuthor = "";
    private int generation;
    private String skullOwner = "";
    private boolean hasLodestone;
    private String world = "";
    private String x = "0";
    private String y = "0";
    private String z = "0";
    private boolean tracked;
    private String instrument = "";
    private int axolotl;
    private int fishPattern;
    private int fishBody;
    private int fishPatternColor;
    private String power = "1";
    private int bannerBase;

    public SpecialTab(EditorScreen screen, ItemPayload source, NBTManagerState.Hello hello) {
        super(screen, source, hello);
        original = source.data().special();
        loadPotion();
        loadBook();
        loadCompassAndBuckets();
        loadFireworksAndBanner();
        if (original.stew() != null) {
            for (EffectEntry entry : original.stew().effects()) {
                stewEffects.add(EffectDraft.of(entry));
            }
        }
        if (original.skull() != null) {
            skullOwner = original.skull().owner();
        }
        if (original.horn() != null) {
            instrument = original.horn().instrument();
        }
    }

    private void loadPotion() {
        SpecialData.Potion potion = original.potion();
        if (potion == null) {
            return;
        }
        potionType = potion.baseType();
        for (EffectEntry entry : potion.effects()) {
            potionEffects.add(EffectDraft.of(entry));
        }
    }

    private void loadBook() {
        SpecialData.Book book = original.book();
        if (book == null) {
            return;
        }
        bookTitle = book.title() == null ? "" : book.title();
        bookAuthor = book.author() == null ? "" : book.author();
        generation = Math.max(0, GENERATIONS.indexOf(book.generation()));
    }

    private void loadCompassAndBuckets() {
        SpecialData.Compass compass = original.compass();
        if (compass != null) {
            tracked = compass.tracked();
            SpecialData.Lodestone lodestone = compass.lodestone();
            if (lodestone != null) {
                hasLodestone = true;
                world = lodestone.world();
                x = String.valueOf(lodestone.x());
                y = String.valueOf(lodestone.y());
                z = String.valueOf(lodestone.z());
            }
        }
        if (original.axolotl() != null) {
            axolotl = Math.max(0, AXOLOTL_VARIANTS.indexOf(original.axolotl().variant()));
        }
        SpecialData.Fish fish = original.fish();
        if (fish != null) {
            fishPattern = Math.max(0, FISH_PATTERNS.indexOf(fish.pattern()));
            fishBody = Math.max(0, DYE_COLORS.indexOf(fish.bodyColor()));
            fishPatternColor = Math.max(0, DYE_COLORS.indexOf(fish.patternColor()));
        }
    }

    private void loadFireworksAndBanner() {
        SpecialData.Rocket rocket = original.rocket();
        if (rocket != null) {
            power = String.valueOf(rocket.power());
            for (SpecialData.Explosion explosion : rocket.explosions()) {
                rocketExplosions.add(ExplosionDraft.of(explosion));
            }
        }
        SpecialData.Star star = original.star();
        if (star != null && star.explosion() != null) {
            starHasExplosion = true;
            starExplosion = ExplosionDraft.of(star.explosion());
        }
        SpecialData.Banner banner = original.banner();
        if (banner != null) {
            bannerBase = banner.baseColor() == null ? 0 : Math.max(0, DYE_COLORS.indexOf(banner.baseColor()));
            for (SpecialData.PatternEntry entry : banner.patterns()) {
                patterns.add(new PatternDraft(entry.pattern(), Math.max(1, DYE_COLORS.indexOf(entry.color()))));
            }
        }
    }

    @Override
    public Tab tab() {
        return Tab.SPECIAL;
    }

    // ---------- Rows ----------

    @Override
    protected List<Row> rows() {
        List<Row> rows = new ArrayList<>();
        if (original.potion() != null) {
            addPotionRows(rows);
        }
        if (original.stew() != null) {
            rows.add(headingRow(Text.translatable("nbtmanager.special.stew")));
            rows.addAll(effectRows(stewEffects, true));
        }
        if (original.book() != null) {
            addBookRows(rows);
        }
        if (original.skull() != null) {
            rows.add(textRow(Text.translatable("nbtmanager.special.skull_owner"), skullOwner, OWNER_LENGTH, null, 0,
                    value -> skullOwner = value, false));
        }
        if (original.compass() != null) {
            addCompassRows(rows);
        }
        if (original.horn() != null) {
            rows.add(keyRow(Text.translatable("nbtmanager.special.instrument"), instrument,
                    value -> instrument = value, RegistryIds::instrumentChoices,
                    Text.translatable("nbtmanager.picker.instrument")));
        }
        addBucketRows(rows);
        if (original.rocket() != null) {
            addRocketRows(rows);
        }
        if (original.star() != null) {
            addStarRows(rows);
        }
        if (original.banner() != null) {
            addBannerRows(rows);
        }
        return rows;
    }

    private void addPotionRows(List<Row> rows) {
        rows.add(keyRow(Text.translatable("nbtmanager.special.potion_type"), potionType,
                value -> potionType = value, RegistryIds::potionChoices,
                Text.translatable("nbtmanager.picker.potion")));
        rows.add(headingRow(Text.translatable("nbtmanager.special.potion_effects")));
        rows.addAll(effectRows(potionEffects, false));
    }

    private void addBookRows(List<Row> rows) {
        rows.add(textRow(Text.translatable("nbtmanager.special.book_title"), bookTitle, MAX_BOOK_TITLE, null, 0,
                value -> bookTitle = value, false));
        rows.add(textRow(Text.translatable("nbtmanager.special.book_author"), bookAuthor, MAX_BOOK_AUTHOR, null, 0,
                value -> bookAuthor = value, false));
        rows.add(cycleRow(Text.translatable("nbtmanager.special.book_generation"), () -> generation,
                value -> generation = value, GENERATIONS.size(), value -> optionName("generation",
                        GENERATIONS.get(value))));
    }

    private void addCompassRows(List<Row> rows) {
        rows.add(toggleRow(Text.translatable("nbtmanager.special.compass_target"), () -> hasLodestone, value -> {
            hasLodestone = value;
            rebuild();
        }));
        if (!hasLodestone) {
            return;
        }
        rows.add(textRow(Text.translatable("nbtmanager.special.compass_world"), world, ID_LENGTH, null, 0,
                value -> world = value, false));
        rows.add(coordinateRow("nbtmanager.special.compass_x", x, value -> x = value));
        rows.add(coordinateRow("nbtmanager.special.compass_y", y, value -> y = value));
        rows.add(coordinateRow("nbtmanager.special.compass_z", z, value -> z = value));
        rows.add(new Row(CONTROL_HEIGHT, rowTop -> button(left(), rowTop, POSITION_BUTTON_WIDTH,
                Text.translatable("nbtmanager.button.my_position"), this::useMyPosition)));
        rows.add(toggleRow(Text.translatable("nbtmanager.special.compass_tracked"), () -> tracked,
                value -> tracked = value));
    }

    private Row coordinateRow(String key, String value, Consumer<String> setter) {
        return textRow(Text.translatable(key), value, NUMBER_FIELD_LENGTH, text -> COORDINATE.matcher(text).matches(),
                NUMBER_FIELD_WIDTH, setter, false);
    }

    /** Fills the target with the player's dimension and block position. */
    private void useMyPosition() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null) {
            return;
        }
        world = client.world.getRegistryKey().getValue().toString();
        x = String.valueOf(client.player.getBlockX());
        y = String.valueOf(client.player.getBlockY());
        z = String.valueOf(client.player.getBlockZ());
        rebuild();
        screen.onChanged(false);
    }

    private void addBucketRows(List<Row> rows) {
        if (original.axolotl() != null) {
            rows.add(cycleRow(Text.translatable("nbtmanager.special.axolotl"), () -> axolotl,
                    value -> axolotl = value, AXOLOTL_VARIANTS.size(),
                    value -> optionName("axolotl", AXOLOTL_VARIANTS.get(value))));
        }
        if (original.fish() != null) {
            rows.add(cycleRow(Text.translatable("nbtmanager.special.fish_pattern"), () -> fishPattern,
                    value -> fishPattern = value, FISH_PATTERNS.size(),
                    value -> optionName("fish", FISH_PATTERNS.get(value))));
            rows.add(cycleRow(Text.translatable("nbtmanager.special.fish_body"), () -> fishBody,
                    value -> fishBody = value, DYE_COLORS.size(), value -> optionName("dye", DYE_COLORS.get(value))));
            rows.add(cycleRow(Text.translatable("nbtmanager.special.fish_pattern_color"), () -> fishPatternColor,
                    value -> fishPatternColor = value, DYE_COLORS.size(),
                    value -> optionName("dye", DYE_COLORS.get(value))));
        }
    }

    private void addRocketRows(List<Row> rows) {
        rows.add(textRow(Text.translatable("nbtmanager.special.firework_power"), power, POWER_FIELD_LENGTH,
                text -> POWER.matcher(text).matches(), POWER_FIELD_WIDTH, value -> power = value, false));
        for (ExplosionDraft explosion : rocketExplosions) {
            addExplosionRows(rows, explosion, () -> {
                rocketExplosions.remove(explosion);
                rebuild();
                screen.onChanged(false);
            });
        }
        rows.add(new Row(CONTROL_HEIGHT, rowTop -> {
            ButtonWidget add = button(left(), rowTop, ADD_BUTTON_WIDTH,
                    Text.translatable("nbtmanager.button.add_explosion"), () -> {
                        rocketExplosions.add(ExplosionDraft.blank());
                        rebuildAtEnd();
                        screen.onChanged(false);
                    });
            add.active = rocketExplosions.size() < NBTManagerProtocol.MAX_EXPLOSIONS;
        }));
    }

    private void addStarRows(List<Row> rows) {
        rows.add(toggleRow(Text.translatable("nbtmanager.special.star_explosion"), () -> starHasExplosion,
                value -> {
                    starHasExplosion = value;
                    rebuild();
                }));
        if (starHasExplosion) {
            addExplosionRows(rows, starExplosion, null);
        }
    }

    private void addExplosionRows(List<Row> rows, ExplosionDraft draft, @Nullable Runnable onRemove) {
        rows.add(new Row(CONTROL_HEIGHT, rowTop -> {
            label(left(), rowTop, Text.translatable("nbtmanager.special.explosion"));
            if (onRemove != null) {
                button(left() + contentWidth() - SMALL_BUTTON, rowTop, SMALL_BUTTON, Text.literal("X"), onRemove);
            }
        }));
        rows.add(cycleRow(Text.translatable("nbtmanager.special.explosion_type"), () -> draft.type,
                value -> draft.type = value, ExplosionDraft.TYPES.size(),
                value -> optionName("firework", ExplosionDraft.TYPES.get(value))));
        rows.add(colorListRow("nbtmanager.special.explosion_colors", () -> draft.colors,
                value -> draft.colors = value, rgb -> draft.addColor(rgb)));
        rows.add(colorListRow("nbtmanager.special.explosion_fade", () -> draft.fade, value -> draft.fade = value,
                rgb -> draft.addFade(rgb)));
        rows.add(toggleRow(Text.translatable("nbtmanager.special.explosion_flicker"), () -> draft.flicker,
                value -> draft.flicker = value));
        rows.add(toggleRow(Text.translatable("nbtmanager.special.explosion_trail"), () -> draft.trail,
                value -> draft.trail = value));
    }

    /** A hex color list with a button that opens the color picker and appends the chosen color. */
    private Row colorListRow(String key, Supplier<String> current, Consumer<String> setter, IntConsumer append) {
        return new Row(CONTROL_HEIGHT, rowTop -> {
            label(left(), rowTop, Text.translatable(key));
            int fieldWidth = contentWidth() - LABEL_WIDTH - SMALL_BUTTON - GAP;
            TextFieldWidget field = textField(left() + LABEL_WIDTH, rowTop, fieldWidth, current.get(),
                    NBTManagerProtocol.MAX_FIREWORK_COLORS * (ColorText.HEX_LENGTH + 1), value -> {
                        setter.accept(value);
                        screen.onChanged(false);
                    });
            markValid(field, ColorText.isList(current.get()));
            button(left() + LABEL_WIDTH + fieldWidth + GAP, rowTop, SMALL_BUTTON, Text.literal(PICKER_LABEL), () ->
                    screen.open(parent -> new ColorPickerScreen(parent, result -> {
                        append.accept(result.rgb());
                        screen.onChanged(false);
                    })));
        });
    }

    private void addBannerRows(List<Row> rows) {
        if (original.banner().baseSupported()) {
            rows.add(cycleRow(Text.translatable("nbtmanager.special.banner_base"), () -> bannerBase,
                    value -> bannerBase = value, DYE_COLORS.size(),
                    value -> optionName("dye", DYE_COLORS.get(value))));
        }
        for (PatternDraft draft : patterns) {
            rows.add(patternRow(draft));
        }
        rows.add(new Row(CONTROL_HEIGHT, rowTop -> {
            ButtonWidget add = button(left(), rowTop, ADD_BUTTON_WIDTH,
                    Text.translatable("nbtmanager.button.add_pattern"), () -> {
                        patterns.add(new PatternDraft("minecraft:stripe_bottom", 1));
                        rebuildAtEnd();
                        screen.onChanged(false);
                    });
            add.active = patterns.size() < NBTManagerProtocol.MAX_PATTERNS;
        }));
    }

    private Row patternRow(PatternDraft draft) {
        return new Row(CONTROL_HEIGHT, rowTop -> {
            int colorWidth = NUMBER_FIELD_WIDTH;
            int keyWidth = contentWidth() - 2 * (SMALL_BUTTON + GAP) - colorWidth - GAP;
            TextFieldWidget key = textField(left(), rowTop, keyWidth, draft.pattern, ID_LENGTH, value -> {
                draft.pattern = value;
                screen.onChanged(false);
            });
            markValid(key, !draft.pattern.isBlank() && isIdOrBlank(draft.pattern));
            int next = left() + keyWidth + GAP;
            button(next, rowTop, SMALL_BUTTON, Text.literal(PICKER_LABEL), () ->
                    screen.openPicker(Text.translatable("nbtmanager.picker.banner_pattern"),
                            RegistryIds.bannerPatternChoices(), Set.of(), id -> {
                                draft.pattern = id.toString();
                                screen.onChanged(false);
                            }));
            next += SMALL_BUTTON + GAP;
            ButtonWidget[] holder = new ButtonWidget[1];
            holder[0] = button(next, rowTop, colorWidth, optionName("dye", DYE_COLORS.get(draft.color)), () -> {
                draft.color = draft.color % (DYE_COLORS.size() - 1) + 1;
                holder[0].setMessage(optionName("dye", DYE_COLORS.get(draft.color)));
                screen.onChanged(false);
            });
            next += colorWidth + GAP;
            button(next, rowTop, SMALL_BUTTON, Text.literal("X"), () -> {
                patterns.remove(draft);
                rebuild();
                screen.onChanged(false);
            });
        });
    }

    /** Returns the name of an option of an enumeration; the empty option is shown as "none". */
    private static Text optionName(String group, String name) {
        if (name.isEmpty()) {
            return Text.translatable("nbtmanager.option.none");
        }
        return Text.translatable("nbtmanager." + group + "." + name.toLowerCase(Locale.ROOT));
    }

    // ---------- Merging ----------

    @Override
    public ItemData merge(ItemData base) {
        return base.withSpecial(new SpecialData(
                mergedPotion(), mergedStew(), mergedBook(),
                original.skull() == null ? null : new SpecialData.Skull(skullOwner.trim()),
                mergedCompass(),
                original.horn() == null ? null : new SpecialData.Horn(idOrEmpty(instrument)),
                original.axolotl() == null ? null : new SpecialData.Axolotl(AXOLOTL_VARIANTS.get(axolotl)),
                original.fish() == null ? null : new SpecialData.Fish(FISH_PATTERNS.get(fishPattern),
                        DYE_COLORS.get(fishBody), DYE_COLORS.get(fishPatternColor)),
                mergedRocket(), mergedStar(), mergedBanner()));
    }

    private SpecialData.@Nullable Potion mergedPotion() {
        SpecialData.Potion potion = original.potion();
        if (potion == null) {
            return null;
        }
        return new SpecialData.Potion(idOrEmpty(potionType), effectEntries(potionEffects, potion.effects(), false));
    }

    private SpecialData.@Nullable Stew mergedStew() {
        SpecialData.Stew stew = original.stew();
        return stew == null ? null : new SpecialData.Stew(effectEntries(stewEffects, stew.effects(), true));
    }

    private SpecialData.@Nullable Book mergedBook() {
        return original.book() == null ? null : new SpecialData.Book(blankToNull(bookTitle),
                blankToNull(bookAuthor), GENERATIONS.get(generation));
    }

    private SpecialData.@Nullable Compass mergedCompass() {
        SpecialData.Compass compass = original.compass();
        if (compass == null) {
            return null;
        }
        SpecialData.Lodestone fallback = compass.lodestone();
        SpecialData.Lodestone target = null;
        if (hasLodestone) {
            target = new SpecialData.Lodestone(idOrEmpty(world),
                    parseInt(x, fallback == null ? 0 : fallback.x()),
                    parseInt(y, fallback == null ? 0 : fallback.y()),
                    parseInt(z, fallback == null ? 0 : fallback.z()));
        }
        return new SpecialData.Compass(target, tracked);
    }

    private SpecialData.@Nullable Rocket mergedRocket() {
        SpecialData.Rocket rocket = original.rocket();
        if (rocket == null) {
            return null;
        }
        List<SpecialData.Explosion> explosions = new ArrayList<>(rocketExplosions.size());
        for (int i = 0; i < rocketExplosions.size(); i++) {
            SpecialData.Explosion fallback = i < rocket.explosions().size() ? rocket.explosions().get(i) : null;
            explosions.add(rocketExplosions.get(i).toExplosion(fallback));
        }
        return new SpecialData.Rocket(parseInt(power, rocket.power()), List.copyOf(explosions));
    }

    private SpecialData.@Nullable Star mergedStar() {
        SpecialData.Star star = original.star();
        if (star == null) {
            return null;
        }
        return new SpecialData.Star(starHasExplosion ? starExplosion.toExplosion(star.explosion()) : null);
    }

    private SpecialData.@Nullable Banner mergedBanner() {
        SpecialData.Banner banner = original.banner();
        if (banner == null) {
            return null;
        }
        List<SpecialData.PatternEntry> entries = new ArrayList<>(patterns.size());
        for (PatternDraft draft : patterns) {
            entries.add(new SpecialData.PatternEntry(idOrEmpty(draft.pattern), DYE_COLORS.get(draft.color)));
        }
        String base = banner.baseSupported() && bannerBase > 0 ? DYE_COLORS.get(bannerBase) : null;
        return new SpecialData.Banner(banner.baseSupported(), base, List.copyOf(entries));
    }

    // ---------- Validation ----------

    @Override
    public @Nullable String validate() {
        String error = validateTexts();
        if (error == null && original.potion() != null) {
            error = !isIdOrBlank(potionType) ? ERROR_ID : validateEffects(potionEffects, false);
        }
        if (error == null && original.stew() != null) {
            error = validateEffects(stewEffects, true);
        }
        if (error == null && original.compass() != null && hasLodestone) {
            error = validateCompass();
        }
        if (error == null && original.rocket() != null) {
            error = validateRocket();
        }
        if (error == null && original.star() != null && starHasExplosion && !starExplosion.isValid()) {
            error = ERROR_LIST;
        }
        if (error == null && original.banner() != null) {
            error = validatePatterns();
        }
        return error;
    }

    private @Nullable String validateTexts() {
        String owner = skullOwner.trim();
        if (original.skull() != null && !owner.isEmpty()
                && !UUID_TEXT.matcher(owner).matches() && !PLAYER_NAME.matcher(owner).matches()) {
            return ERROR_ID;
        }
        if (original.horn() != null && !isIdOrBlank(instrument)) {
            return ERROR_ID;
        }
        return null;
    }

    private @Nullable String validateCompass() {
        if (world.isBlank() || !isIdOrBlank(world)) {
            return ERROR_ID;
        }
        for (String coordinate : List.of(x, y, z)) {
            Integer value = parseIntOrNull(coordinate);
            if (value == null || Math.abs((long) value) > MAX_COORDINATE) {
                return ERROR_NUMBER;
            }
        }
        return null;
    }

    private @Nullable String validateRocket() {
        Integer value = parseIntOrNull(power);
        if (value == null || value < 0 || value > MAX_FIREWORK_POWER) {
            return ERROR_NUMBER;
        }
        for (ExplosionDraft explosion : rocketExplosions) {
            if (!explosion.isValid()) {
                return ERROR_LIST;
            }
        }
        return null;
    }

    private @Nullable String validatePatterns() {
        for (PatternDraft draft : patterns) {
            if (draft.pattern.isBlank() || !isIdOrBlank(draft.pattern)) {
                return ERROR_ID;
            }
        }
        return null;
    }
}
