package net.dvmn2.nbtmanager.client.gui.tab;

import net.dvmn2.nbtmanager.client.gui.EditorScreen;
import net.dvmn2.nbtmanager.client.gui.RegistryIds;
import net.dvmn2.nbtmanager.client.gui.SlotPickerScreen;
import net.dvmn2.nbtmanager.client.network.ComponentMode;
import net.dvmn2.nbtmanager.client.network.EffectEntry;
import net.dvmn2.nbtmanager.client.network.FoodData;
import net.dvmn2.nbtmanager.client.network.ItemData;
import net.dvmn2.nbtmanager.client.network.ItemPayload;
import net.dvmn2.nbtmanager.client.network.NBTManagerProtocol;
import net.dvmn2.nbtmanager.client.network.SlotFingerprint;
import net.dvmn2.nbtmanager.client.network.Tab;
import net.dvmn2.nbtmanager.client.state.NBTManagerState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Edits the food, consumable and use remainder components: what eating or drinking the item does and what it
 * leaves behind.
 */
public final class FoodTab extends EffectListTab {

    private static final List<String> ANIMATIONS = List.of("none", "eat", "drink", "block", "bow", "trident",
            "crossbow", "spyglass", "toot_horn", "brush", "bundle", "spear");
    private static final List<String> KIND_NAMES = List.of("apply", "remove", "clear", "teleport", "sound");
    private static final int MAX_NUTRITION = 1000;
    private static final float MAX_SATURATION = 1000f;
    private static final float MAX_CONSUME_SECONDS = 3600f;
    private static final float MAX_TELEPORT_DIAMETER = 1000f;
    private static final int NUMBER_FIELD_WIDTH = 70;
    private static final int NUMBER_FIELD_LENGTH = 9;
    private static final int ADD_BUTTON_WIDTH = 140;
    private static final int PICK_BUTTON_WIDTH = 200;
    private static final String LIST_SEPARATOR = ",";
    private static final String PICKER_LABEL = "...";
    private static final String ERROR_REMAINDER = "nbtmanager.error.remainder";
    private static final Pattern DIGITS = Pattern.compile("\\d{0,9}");
    private static final Pattern DECIMAL = Pattern.compile("-?\\d{0,6}(\\.\\d{0,4})?");

    /** Mutable draft of one consume effect; only the fields of its kind are used. */
    private static final class ConsumeDraft {
        private final int kind;
        private String probability = "1.0";
        private final List<EffectDraft> effects = new ArrayList<>();
        private String removed = "";
        private String diameter = "16.0";
        private String sound = "";

        private ConsumeDraft(int kind) {
            this.kind = kind;
        }
    }

    private final FoodData original;
    private final Map<Integer, Long> slotFingerprints = new HashMap<>();
    private final List<ConsumeDraft> consumeEffects = new ArrayList<>();
    private ComponentMode foodMode;
    private String nutrition;
    private String saturation;
    private boolean canAlwaysEat;
    private ComponentMode consumableMode;
    private String consumeSeconds;
    private int animation;
    private String sound;
    private boolean particles;
    private ComponentMode remainderMode;
    private int remainderSlot = -1;
    private long remainderFingerprint;
    private int newEffectKind;

    public FoodTab(EditorScreen screen, ItemPayload source, NBTManagerState.Hello hello) {
        super(screen, source, hello);
        original = source.data().food();
        for (SlotFingerprint entry : source.slotFingerprints()) {
            slotFingerprints.put(entry.slot(), entry.fingerprint());
        }
        FoodData.Food food = original.food();
        foodMode = food.mode();
        nutrition = String.valueOf(food.nutrition());
        saturation = String.valueOf(food.saturation());
        canAlwaysEat = food.canAlwaysEat();
        FoodData.Consumable consumable = original.consumable();
        consumableMode = consumable.mode();
        consumeSeconds = String.valueOf(consumable.consumeSeconds());
        animation = Math.max(0, ANIMATIONS.indexOf(consumable.animation()));
        sound = consumable.sound();
        particles = consumable.particles();
        for (FoodData.ConsumeEffect effect : consumable.effects()) {
            consumeEffects.add(draftOf(effect));
        }
        remainderMode = original.remainder().mode();
    }

    @Override
    public Tab tab() {
        return Tab.FOOD;
    }

    @Override
    protected List<Row> rows() {
        List<Row> rows = new ArrayList<>();
        rows.add(headingRow(Text.translatable("nbtmanager.food.heading_food")));
        rows.add(modeRow(Text.translatable("nbtmanager.food.mode"), () -> foodMode, value -> foodMode = value));
        if (foodMode == ComponentMode.CUSTOM) {
            rows.add(textRow(Text.translatable("nbtmanager.food.nutrition"), nutrition, NUMBER_FIELD_LENGTH,
                    text -> DIGITS.matcher(text).matches(), NUMBER_FIELD_WIDTH, value -> nutrition = value, false));
            rows.add(textRow(Text.translatable("nbtmanager.food.saturation"), saturation, NUMBER_FIELD_LENGTH,
                    text -> DECIMAL.matcher(text).matches(), NUMBER_FIELD_WIDTH, value -> saturation = value,
                    false));
            rows.add(toggleRow(Text.translatable("nbtmanager.food.can_always_eat"), () -> canAlwaysEat,
                    value -> canAlwaysEat = value));
        }
        rows.add(headingRow(Text.translatable("nbtmanager.food.heading_consumable")));
        rows.add(modeRow(Text.translatable("nbtmanager.food.mode"), () -> consumableMode,
                value -> consumableMode = value));
        if (consumableMode == ComponentMode.CUSTOM) {
            addConsumableRows(rows);
        }
        rows.add(headingRow(Text.translatable("nbtmanager.food.heading_remainder")));
        rows.add(modeRow(Text.translatable("nbtmanager.food.mode"), () -> remainderMode,
                value -> remainderMode = value));
        if (remainderMode == ComponentMode.CUSTOM) {
            rows.add(remainderInfoRow());
            rows.add(remainderPickRow());
        }
        return rows;
    }

    // ---------- Consumable rows ----------

    private void addConsumableRows(List<Row> rows) {
        rows.add(textRow(Text.translatable("nbtmanager.food.consume_seconds"), consumeSeconds, NUMBER_FIELD_LENGTH,
                text -> DECIMAL.matcher(text).matches(), NUMBER_FIELD_WIDTH, value -> consumeSeconds = value,
                false));
        rows.add(cycleRow(Text.translatable("nbtmanager.food.animation"), () -> animation,
                value -> animation = value, ANIMATIONS.size(),
                value -> Text.translatable("nbtmanager.animation." + ANIMATIONS.get(value))));
        rows.add(keyRow(Text.translatable("nbtmanager.food.sound"), sound, value -> sound = value,
                RegistryIds::soundChoices, Text.translatable("nbtmanager.picker.sound")));
        rows.add(toggleRow(Text.translatable("nbtmanager.food.particles"), () -> particles,
                value -> particles = value));
        for (ConsumeDraft draft : consumeEffects) {
            addConsumeEffectRows(rows, draft);
        }
        rows.add(addEffectRow());
    }

    private void addConsumeEffectRows(List<Row> rows, ConsumeDraft draft) {
        rows.add(new Row(CONTROL_HEIGHT, rowTop -> {
            label(left(), rowTop, Text.translatable("nbtmanager.consume." + KIND_NAMES.get(draft.kind)));
            button(left() + contentWidth() - SMALL_BUTTON, rowTop, SMALL_BUTTON, Text.literal("X"), () -> {
                consumeEffects.remove(draft);
                rebuild();
                screen.onChanged(false);
            });
        }));
        switch (draft.kind) {
            case FoodData.ConsumeEffect.APPLY_EFFECTS -> {
                rows.add(textRow(Text.translatable("nbtmanager.consume.probability"), draft.probability,
                        NUMBER_FIELD_LENGTH, text -> DECIMAL.matcher(text).matches(), NUMBER_FIELD_WIDTH,
                        value -> draft.probability = value, false));
                rows.addAll(effectRows(draft.effects, false));
            }
            case FoodData.ConsumeEffect.REMOVE_EFFECTS -> rows.add(removedRow(draft));
            case FoodData.ConsumeEffect.TELEPORT -> rows.add(textRow(
                    Text.translatable("nbtmanager.consume.diameter"), draft.diameter, NUMBER_FIELD_LENGTH,
                    text -> DECIMAL.matcher(text).matches(), NUMBER_FIELD_WIDTH, value -> draft.diameter = value,
                    false));
            case FoodData.ConsumeEffect.PLAY_SOUND -> rows.add(keyRow(
                    Text.translatable("nbtmanager.food.sound"), draft.sound, value -> draft.sound = value,
                    RegistryIds::soundChoices, Text.translatable("nbtmanager.picker.sound")));
            default -> {
                // Clearing every effect has no values to edit.
            }
        }
    }

    /** The list of effect keys a consume effect removes, with a picker that appends one. */
    private Row removedRow(ConsumeDraft draft) {
        return new Row(CONTROL_HEIGHT, rowTop -> {
            label(left(), rowTop, Text.translatable("nbtmanager.consume.removed"));
            int fieldWidth = contentWidth() - LABEL_WIDTH - SMALL_BUTTON - GAP;
            TextFieldWidget field = textField(left() + LABEL_WIDTH, rowTop, fieldWidth, draft.removed,
                    NBTManagerProtocol.MAX_EFFECTS * ID_LENGTH, value -> {
                        draft.removed = value;
                        screen.onChanged(false);
                    });
            markValid(field, keyList(draft.removed) != null);
            button(left() + LABEL_WIDTH + fieldWidth + GAP, rowTop, SMALL_BUTTON, Text.literal(PICKER_LABEL), () ->
                    screen.openPicker(Text.translatable("nbtmanager.picker.effect"), RegistryIds.effectChoices(),
                            Set.of(), id -> {
                                draft.removed = draft.removed.isBlank() ? id.toString()
                                        : draft.removed.trim() + LIST_SEPARATOR + id;
                                screen.onChanged(false);
                            }));
        });
    }

    private Row addEffectRow() {
        return new Row(CONTROL_HEIGHT, rowTop -> {
            ButtonWidget[] holder = new ButtonWidget[1];
            holder[0] = button(left(), rowTop, ADD_BUTTON_WIDTH, kindText(newEffectKind), () -> {
                newEffectKind = (newEffectKind + 1) % KIND_NAMES.size();
                holder[0].setMessage(kindText(newEffectKind));
            });
            ButtonWidget add = button(left() + ADD_BUTTON_WIDTH + GAP, rowTop, ADD_BUTTON_WIDTH,
                    Text.translatable("nbtmanager.button.add_consume_effect"), () -> {
                        consumeEffects.add(new ConsumeDraft(newEffectKind));
                        rebuildAtEnd();
                        screen.onChanged(false);
                    });
            add.active = consumeEffects.size() < NBTManagerProtocol.MAX_CONSUME_EFFECTS;
        });
    }

    private static Text kindText(int kind) {
        return Text.translatable("nbtmanager.consume." + KIND_NAMES.get(kind));
    }

    // ---------- Remainder rows ----------

    private Row remainderInfoRow() {
        return new Row(CONTROL_HEIGHT, rowTop ->
                label(left(), rowTop, Text.translatable("nbtmanager.food.remainder_is", remainderDescription())));
    }

    private Row remainderPickRow() {
        return new Row(CONTROL_HEIGHT, rowTop -> {
            button(left(), rowTop, PICK_BUTTON_WIDTH, Text.translatable("nbtmanager.button.pick_remainder"),
                    this::pickRemainder);
            ButtonWidget keep = button(left() + PICK_BUTTON_WIDTH + GAP, rowTop, ADD_BUTTON_WIDTH,
                    Text.translatable("nbtmanager.button.keep_remainder"), () -> {
                        remainderSlot = -1;
                        remainderFingerprint = 0L;
                        rebuild();
                        screen.onChanged(false);
                    });
            keep.active = remainderSlot >= 0;
        });
    }

    private void pickRemainder() {
        Map<Integer, Long> choices = new HashMap<>(slotFingerprints);
        screen.open(parent -> new SlotPickerScreen(parent, choices, slot -> {
            Long fingerprint = choices.get(slot);
            if (fingerprint != null) {
                remainderSlot = slot;
                remainderFingerprint = fingerprint;
                screen.onChanged(false);
            }
        }));
    }

    /** Describes the remainder as it will be after saving: the chosen inventory item or the current one. */
    private Text remainderDescription() {
        if (remainderSlot >= 0) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player != null) {
                ItemStack stack = client.player.getInventory().getStack(remainderSlot);
                return Text.empty().append(stack.getName()).append(Text.literal(" x" + stack.getCount()));
            }
        }
        FoodData.Held current = original.remainder().current();
        if (current == null) {
            return Text.translatable("nbtmanager.food.remainder_none");
        }
        return Text.literal(current.type() + " x" + current.amount());
    }

    // ---------- Merging ----------

    @Override
    public ItemData merge(ItemData base) {
        FoodData.Food food = original.food();
        FoodData.Consumable consumable = original.consumable();
        return base.withFood(new FoodData(
                new FoodData.Food(foodMode, parseInt(nutrition, food.nutrition()),
                        parseFloat(saturation, food.saturation()), canAlwaysEat),
                new FoodData.Consumable(consumableMode, parseFloat(consumeSeconds, consumable.consumeSeconds()),
                        ANIMATIONS.get(animation), idOrEmpty(sound), particles, mergedEffects()),
                new FoodData.Remainder(remainderMode, original.remainder().current(), remainderSlot,
                        remainderSlot >= 0 ? remainderFingerprint : 0L)));
    }

    private List<FoodData.ConsumeEffect> mergedEffects() {
        List<FoodData.ConsumeEffect> originals = original.consumable().effects();
        List<FoodData.ConsumeEffect> merged = new ArrayList<>(consumeEffects.size());
        for (int i = 0; i < consumeEffects.size(); i++) {
            FoodData.ConsumeEffect fallback = i < originals.size() ? originals.get(i) : null;
            merged.add(effectOf(consumeEffects.get(i), fallback));
        }
        return List.copyOf(merged);
    }

    private static FoodData.ConsumeEffect effectOf(ConsumeDraft draft, FoodData.@Nullable ConsumeEffect fallback) {
        boolean same = fallback != null && fallback.kind() == draft.kind;
        return switch (draft.kind) {
            case FoodData.ConsumeEffect.APPLY_EFFECTS -> new FoodData.ConsumeEffect(draft.kind,
                    parseFloat(draft.probability, same ? fallback.probability() : 1f),
                    effectEntries(draft.effects, same ? fallback.effects() : List.<EffectEntry>of(), false),
                    List.of(), 0f, "");
            case FoodData.ConsumeEffect.REMOVE_EFFECTS -> {
                List<String> keys = keyList(draft.removed);
                yield new FoodData.ConsumeEffect(draft.kind, 0f, List.of(),
                        keys == null ? (same ? fallback.removed() : List.of()) : keys, 0f, "");
            }
            case FoodData.ConsumeEffect.TELEPORT -> new FoodData.ConsumeEffect(draft.kind, 0f, List.of(),
                    List.of(), parseFloat(draft.diameter, same ? fallback.diameter() : 0f), "");
            case FoodData.ConsumeEffect.PLAY_SOUND -> new FoodData.ConsumeEffect(draft.kind, 0f, List.of(),
                    List.of(), 0f, idOrEmpty(draft.sound));
            default -> new FoodData.ConsumeEffect(draft.kind, 0f, List.of(), List.of(), 0f, "");
        };
    }

    private static ConsumeDraft draftOf(FoodData.ConsumeEffect effect) {
        ConsumeDraft draft = new ConsumeDraft(effect.kind());
        draft.probability = String.valueOf(effect.probability());
        for (EffectEntry entry : effect.effects()) {
            draft.effects.add(EffectDraft.of(entry));
        }
        draft.removed = String.join(LIST_SEPARATOR, effect.removed());
        draft.diameter = String.valueOf(effect.diameter());
        draft.sound = effect.sound();
        return draft;
    }

    /** Returns the keys of a comma separated list, or null when an entry is not an identifier. */
    private static @Nullable List<String> keyList(String text) {
        List<String> keys = new ArrayList<>();
        if (text.isBlank()) {
            return keys;
        }
        for (String part : text.split(LIST_SEPARATOR, -1)) {
            String trimmed = part.trim();
            if (trimmed.isEmpty() || !isIdOrBlank(trimmed)) {
                return null;
            }
            keys.add(normalizeId(trimmed));
        }
        return List.copyOf(keys);
    }

    // ---------- Validation ----------

    @Override
    public @Nullable String validate() {
        String error = null;
        if (foodMode == ComponentMode.CUSTOM) {
            error = validateFood();
        }
        if (error == null && consumableMode == ComponentMode.CUSTOM) {
            error = validateConsumable();
        }
        if (error == null && remainderMode == ComponentMode.CUSTOM && remainderSlot < 0
                && original.remainder().current() == null) {
            error = ERROR_REMAINDER;
        }
        return error;
    }

    private @Nullable String validateFood() {
        Integer nutritionValue = parseIntOrNull(nutrition);
        Float saturationValue = parseFloatOrNull(saturation);
        boolean valid = nutritionValue != null && nutritionValue >= 0 && nutritionValue <= MAX_NUTRITION
                && saturationValue != null && Math.abs(saturationValue) <= MAX_SATURATION;
        return valid ? null : ERROR_NUMBER;
    }

    private @Nullable String validateConsumable() {
        Float seconds = parseFloatOrNull(consumeSeconds);
        if (seconds == null || seconds < 0f || seconds > MAX_CONSUME_SECONDS) {
            return ERROR_NUMBER;
        }
        if (!isIdOrBlank(sound)) {
            return ERROR_ID;
        }
        for (ConsumeDraft draft : consumeEffects) {
            String error = validateEffect(draft);
            if (error != null) {
                return error;
            }
        }
        return null;
    }

    private static @Nullable String validateEffect(ConsumeDraft draft) {
        return switch (draft.kind) {
            case FoodData.ConsumeEffect.APPLY_EFFECTS -> validateApply(draft);
            case FoodData.ConsumeEffect.REMOVE_EFFECTS -> keyList(draft.removed) == null ? ERROR_ID : null;
            case FoodData.ConsumeEffect.TELEPORT -> isInRange(parseFloatOrNull(draft.diameter),
                    MAX_TELEPORT_DIAMETER) ? null : ERROR_NUMBER;
            case FoodData.ConsumeEffect.PLAY_SOUND ->
                    draft.sound.isBlank() || !isIdOrBlank(draft.sound) ? ERROR_ID : null;
            default -> null;
        };
    }

    private static @Nullable String validateApply(ConsumeDraft draft) {
        if (!isInRange(parseFloatOrNull(draft.probability), 1f)) {
            return ERROR_NUMBER;
        }
        return validateEffects(draft.effects, false);
    }

    /** Returns true if the number exists and lies between zero and {@code max}. */
    private static boolean isInRange(@Nullable Float value, float max) {
        return value != null && value >= 0f && value <= max;
    }
}
