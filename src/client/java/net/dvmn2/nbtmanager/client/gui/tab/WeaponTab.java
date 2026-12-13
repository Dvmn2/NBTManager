package net.dvmn2.nbtmanager.client.gui.tab;

import net.dvmn2.nbtmanager.client.gui.EditorScreen;
import net.dvmn2.nbtmanager.client.gui.RegistryIds;
import net.dvmn2.nbtmanager.client.network.ComponentMode;
import net.dvmn2.nbtmanager.client.network.ItemData;
import net.dvmn2.nbtmanager.client.network.ItemPayload;
import net.dvmn2.nbtmanager.client.network.Tab;
import net.dvmn2.nbtmanager.client.network.WeaponData;
import net.dvmn2.nbtmanager.client.state.NBTManagerState;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/** Edits the spear components: the charge attack (kinetic weapon) and the jab attack (piercing weapon). */
public final class WeaponTab extends EditorTab {

    private static final int MAX_TICKS = 1_000_000;
    private static final float MAX_NUMBER = 1000f;
    private static final int NUMBER_FIELD_WIDTH = 70;
    private static final int NUMBER_FIELD_LENGTH = 9;
    private static final Pattern DIGITS = Pattern.compile("\\d{0,9}");
    private static final Pattern DECIMAL = Pattern.compile("-?\\d{0,6}(\\.\\d{0,4})?");
    private static final List<String> CONDITION_NAMES = List.of("dismount", "knockback", "damage");

    /** Mutable draft of one charge attack condition. */
    private static final class ConditionDraft {
        private boolean present;
        private String ticks;
        private String minSpeed;
        private String minRelativeSpeed;

        private ConditionDraft(WeaponData.@Nullable Condition condition) {
            WeaponData.Condition value = condition == null ? new WeaponData.Condition(0, 0f, 0f) : condition;
            present = condition != null;
            ticks = String.valueOf(value.maxDurationTicks());
            minSpeed = String.valueOf(value.minSpeed());
            minRelativeSpeed = String.valueOf(value.minRelativeSpeed());
        }
    }

    private final WeaponData original;
    private final List<ConditionDraft> conditions = new ArrayList<>();
    private ComponentMode kineticMode;
    private String delayTicks;
    private String cooldownTicks;
    private String damageMultiplier;
    private String forwardMovement;
    private String kineticSound;
    private String kineticHitSound;
    private ComponentMode piercingMode;
    private boolean dealsKnockback;
    private boolean dismounts;
    private String piercingSound;
    private String piercingHitSound;

    public WeaponTab(EditorScreen screen, ItemPayload source, NBTManagerState.Hello hello) {
        super(screen, source, hello);
        original = source.data().weapon();
        WeaponData.Kinetic kinetic = original.kinetic();
        kineticMode = kinetic.mode();
        delayTicks = String.valueOf(kinetic.delayTicks());
        cooldownTicks = String.valueOf(kinetic.contactCooldownTicks());
        damageMultiplier = String.valueOf(kinetic.damageMultiplier());
        forwardMovement = String.valueOf(kinetic.forwardMovement());
        kineticSound = kinetic.sound();
        kineticHitSound = kinetic.hitSound();
        conditions.add(new ConditionDraft(kinetic.dismount()));
        conditions.add(new ConditionDraft(kinetic.knockback()));
        conditions.add(new ConditionDraft(kinetic.damage()));
        WeaponData.Piercing piercing = original.piercing();
        piercingMode = piercing.mode();
        dealsKnockback = piercing.dealsKnockback();
        dismounts = piercing.dismounts();
        piercingSound = piercing.sound();
        piercingHitSound = piercing.hitSound();
    }

    @Override
    public Tab tab() {
        return Tab.WEAPON;
    }

    @Override
    protected List<Row> rows() {
        List<Row> rows = new ArrayList<>();
        rows.add(headingRow(Text.translatable("nbtmanager.weapon.heading_kinetic")));
        rows.add(modeRow(Text.translatable("nbtmanager.weapon.mode"), () -> kineticMode,
                value -> kineticMode = value));
        if (kineticMode == ComponentMode.CUSTOM) {
            addKineticRows(rows);
        }
        rows.add(headingRow(Text.translatable("nbtmanager.weapon.heading_piercing")));
        rows.add(modeRow(Text.translatable("nbtmanager.weapon.mode"), () -> piercingMode,
                value -> piercingMode = value));
        if (piercingMode == ComponentMode.CUSTOM) {
            rows.add(toggleRow(Text.translatable("nbtmanager.weapon.deals_knockback"), () -> dealsKnockback,
                    value -> dealsKnockback = value));
            rows.add(toggleRow(Text.translatable("nbtmanager.weapon.dismounts"), () -> dismounts,
                    value -> dismounts = value));
            rows.add(soundRow("nbtmanager.weapon.sound", piercingSound, value -> piercingSound = value));
            rows.add(soundRow("nbtmanager.weapon.hit_sound", piercingHitSound, value -> piercingHitSound = value));
        }
        return rows;
    }

    private void addKineticRows(List<Row> rows) {
        rows.add(ticksRow("nbtmanager.weapon.delay_ticks", delayTicks, value -> delayTicks = value));
        rows.add(ticksRow("nbtmanager.weapon.cooldown_ticks", cooldownTicks, value -> cooldownTicks = value));
        rows.add(decimalRow("nbtmanager.weapon.damage_multiplier", damageMultiplier,
                value -> damageMultiplier = value));
        rows.add(decimalRow("nbtmanager.weapon.forward_movement", forwardMovement,
                value -> forwardMovement = value));
        rows.add(soundRow("nbtmanager.weapon.sound", kineticSound, value -> kineticSound = value));
        rows.add(soundRow("nbtmanager.weapon.hit_sound", kineticHitSound, value -> kineticHitSound = value));
        for (int i = 0; i < conditions.size(); i++) {
            addConditionRows(rows, CONDITION_NAMES.get(i), conditions.get(i));
        }
    }

    private void addConditionRows(List<Row> rows, String name, ConditionDraft draft) {
        rows.add(toggleRow(Text.translatable("nbtmanager.weapon.condition." + name), () -> draft.present,
                value -> {
                    draft.present = value;
                    rebuild();
                }));
        if (draft.present) {
            rows.add(ticksRow("nbtmanager.weapon.condition_ticks", draft.ticks, value -> draft.ticks = value));
            rows.add(decimalRow("nbtmanager.weapon.condition_speed", draft.minSpeed,
                    value -> draft.minSpeed = value));
            rows.add(decimalRow("nbtmanager.weapon.condition_relative_speed", draft.minRelativeSpeed,
                    value -> draft.minRelativeSpeed = value));
        }
    }

    private Row ticksRow(String key, String value, Consumer<String> setter) {
        return textRow(Text.translatable(key), value, NUMBER_FIELD_LENGTH, text -> DIGITS.matcher(text).matches(),
                NUMBER_FIELD_WIDTH, setter, false);
    }

    private Row decimalRow(String key, String value, Consumer<String> setter) {
        return textRow(Text.translatable(key), value, NUMBER_FIELD_LENGTH, text -> DECIMAL.matcher(text).matches(),
                NUMBER_FIELD_WIDTH, setter, false);
    }

    private Row soundRow(String key, String value, Consumer<String> setter) {
        return keyRow(Text.translatable(key), value, setter, RegistryIds::soundChoices,
                Text.translatable("nbtmanager.picker.sound"));
    }

    // ---------- Merging ----------

    @Override
    public ItemData merge(ItemData base) {
        WeaponData.Kinetic kinetic = original.kinetic();
        WeaponData.Kinetic mergedKinetic = new WeaponData.Kinetic(kineticMode,
                parseInt(delayTicks, kinetic.delayTicks()), parseInt(cooldownTicks, kinetic.contactCooldownTicks()),
                parseFloat(damageMultiplier, kinetic.damageMultiplier()),
                parseFloat(forwardMovement, kinetic.forwardMovement()), idOrEmpty(kineticSound),
                idOrEmpty(kineticHitSound), condition(conditions.get(0), kinetic.dismount()),
                condition(conditions.get(1), kinetic.knockback()), condition(conditions.get(2), kinetic.damage()));
        return base.withWeapon(new WeaponData(mergedKinetic, new WeaponData.Piercing(piercingMode, dealsKnockback,
                dismounts, idOrEmpty(piercingSound), idOrEmpty(piercingHitSound))));
    }

    private static WeaponData.@Nullable Condition condition(ConditionDraft draft,
            WeaponData.@Nullable Condition fallback) {
        if (!draft.present) {
            return null;
        }
        WeaponData.Condition base = fallback == null ? new WeaponData.Condition(0, 0f, 0f) : fallback;
        return new WeaponData.Condition(parseInt(draft.ticks, base.maxDurationTicks()),
                parseFloat(draft.minSpeed, base.minSpeed()),
                parseFloat(draft.minRelativeSpeed, base.minRelativeSpeed()));
    }

    // ---------- Validation ----------

    @Override
    public @Nullable String validate() {
        if (kineticMode == ComponentMode.CUSTOM) {
            String error = validateKinetic();
            if (error != null) {
                return error;
            }
        }
        if (piercingMode == ComponentMode.CUSTOM
                && (!isIdOrBlank(piercingSound) || !isIdOrBlank(piercingHitSound))) {
            return ERROR_ID;
        }
        return null;
    }

    private @Nullable String validateKinetic() {
        if (!ticksValid(delayTicks) || !ticksValid(cooldownTicks) || !decimalValid(damageMultiplier)
                || !decimalValid(forwardMovement)) {
            return ERROR_NUMBER;
        }
        if (!isIdOrBlank(kineticSound) || !isIdOrBlank(kineticHitSound)) {
            return ERROR_ID;
        }
        for (ConditionDraft draft : conditions) {
            if (draft.present && (!ticksValid(draft.ticks) || !decimalValid(draft.minSpeed)
                    || !decimalValid(draft.minRelativeSpeed))) {
                return ERROR_NUMBER;
            }
        }
        return null;
    }

    private static boolean ticksValid(String text) {
        Integer value = parseIntOrNull(text);
        return value != null && value >= 0 && value <= MAX_TICKS;
    }

    private static boolean decimalValid(String text) {
        Float value = parseFloatOrNull(text);
        return value != null && Math.abs(value) <= MAX_NUMBER;
    }
}
