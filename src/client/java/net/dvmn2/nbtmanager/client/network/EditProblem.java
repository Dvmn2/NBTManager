package net.dvmn2.nbtmanager.client.network;

import org.jetbrains.annotations.Nullable;

/**
 * Why the server rejected an edit with {@link EditResult#INVALID_DATA}. The numeric ids are part of the protocol;
 * never renumber. Each problem has a translation {@code nbtmanager.problem.<name>} whose placeholders are the values
 * the server sent.
 */
public enum EditProblem {
    NO_CHANGES(1, "no_changes"),
    TOO_LARGE(2, "too_large"),
    ITEM_NAME_TOO_LONG(3, "item_name_too_long"),
    CUSTOM_NAME_TOO_LONG(4, "custom_name_too_long"),
    LORE_LINE_TOO_LONG(5, "lore_line_too_long"),
    LORE_TOO_MANY_LINES(6, "lore_too_many_lines"),
    LORE_TOO_MANY_LINES_AFTER_BREAKS(7, "lore_too_many_lines_after_breaks"),
    STACK_SIZE_RANGE(8, "stack_size_range"),
    DAMAGE_RANGE(9, "damage_range"),
    MAX_DAMAGE_RANGE(10, "max_damage_range"),
    DAMAGE_ABOVE_MAX(11, "damage_above_max"),
    GLINT_UNKNOWN(12, "glint_unknown"),
    RARITY_UNKNOWN(13, "rarity_unknown"),
    ITEM_MODEL_INVALID(14, "item_model_invalid"),
    MODEL_FLOATS_NOT_FINITE(15, "model_floats_not_finite"),
    AMOUNT_RANGE(16, "amount_range"),
    AMOUNT_ABOVE_STACK(17, "amount_above_stack"),
    ENCHANT_UNKNOWN(18, "enchant_unknown"),
    ENCHANT_LEVEL_RANGE(19, "enchant_level_range"),
    ENCHANT_DUPLICATE(20, "enchant_duplicate"),
    ENCHANT_LEVEL_TOO_HIGH(21, "enchant_level_too_high"),
    ENCHANT_NOT_APPLICABLE(22, "enchant_not_applicable"),
    ENCHANT_CONFLICT(23, "enchant_conflict"),
    ATTRIBUTE_UNKNOWN(24, "attribute_unknown"),
    MODIFIER_ID_INVALID(25, "modifier_id_invalid"),
    OPERATION_UNKNOWN(26, "operation_unknown"),
    SLOT_UNKNOWN(27, "slot_unknown"),
    ATTRIBUTE_AMOUNT_RANGE(28, "attribute_amount_range"),
    MODIFIER_DUPLICATE(29, "modifier_duplicate"),
    FLAG_UNKNOWN(30, "flag_unknown"),
    DATA_KEY_INVALID(31, "data_key_invalid"),
    DATA_TYPE_UNKNOWN(32, "data_type_unknown"),
    DATA_VALUE_INVALID(33, "data_value_invalid"),
    TEXT_REJECTED(34, "text_rejected"),
    ITEM_UNREADABLE(35, "item_unreadable"),
    REPAIR_COST_RANGE(36, "repair_cost_range"),
    COLOR_RANGE(37, "color_range"),
    TRIM_MATERIAL_UNKNOWN(38, "trim_material_unknown"),
    TRIM_PATTERN_UNKNOWN(39, "trim_pattern_unknown"),
    KEY_INVALID(40, "key_invalid"),
    EFFECT_UNKNOWN(41, "effect_unknown"),
    EFFECT_DURATION_RANGE(42, "effect_duration_range"),
    EFFECT_AMPLIFIER_RANGE(43, "effect_amplifier_range"),
    POTION_TYPE_UNKNOWN(44, "potion_type_unknown"),
    BOOK_TITLE_TOO_LONG(45, "book_title_too_long"),
    BOOK_AUTHOR_TOO_LONG(46, "book_author_too_long"),
    BOOK_GENERATION_UNKNOWN(47, "book_generation_unknown"),
    SKULL_OWNER_INVALID(48, "skull_owner_invalid"),
    COMPASS_WORLD_UNKNOWN(49, "compass_world_unknown"),
    COMPASS_POSITION_RANGE(50, "compass_position_range"),
    INSTRUMENT_UNKNOWN(51, "instrument_unknown"),
    AXOLOTL_VARIANT_UNKNOWN(52, "axolotl_variant_unknown"),
    FISH_PATTERN_UNKNOWN(53, "fish_pattern_unknown"),
    DYE_COLOR_UNKNOWN(54, "dye_color_unknown"),
    FIREWORK_POWER_RANGE(55, "firework_power_range"),
    FIREWORK_TYPE_UNKNOWN(56, "firework_type_unknown"),
    BANNER_PATTERN_UNKNOWN(57, "banner_pattern_unknown"),
    EQUIP_SLOT_UNKNOWN(58, "equip_slot_unknown"),
    ENTITY_TYPE_UNKNOWN(59, "entity_type_unknown"),
    NUTRITION_RANGE(60, "nutrition_range"),
    SATURATION_RANGE(61, "saturation_range"),
    CONSUME_SECONDS_RANGE(62, "consume_seconds_range"),
    ANIMATION_UNKNOWN(63, "animation_unknown"),
    CONSUME_EFFECT_UNKNOWN(64, "consume_effect_unknown"),
    PROBABILITY_RANGE(65, "probability_range"),
    TELEPORT_DIAMETER_RANGE(66, "teleport_diameter_range"),
    REMAINDER_MISSING(67, "remainder_missing"),
    REMAINDER_SLOT_INVALID(68, "remainder_slot_invalid"),
    REMAINDER_CHANGED(69, "remainder_changed"),
    KINETIC_TICKS_RANGE(70, "kinetic_ticks_range"),
    KINETIC_NUMBER_RANGE(71, "kinetic_number_range"),
    COMPONENT_MODE_UNKNOWN(72, "component_mode_unknown"),
    MATERIAL_NOT_ALLOWED(73, "material_not_allowed");

    private final int id;
    private final String name;

    EditProblem(int id, String name) {
        this.id = id;
        this.name = name;
    }

    /** Returns the translation key of the message. */
    public String getTranslationKey() {
        return "nbtmanager.problem." + name;
    }

    /** Returns the problem with the given wire id, or null if unknown. */
    public static @Nullable EditProblem fromId(int id) {
        for (EditProblem problem : values()) {
            if (problem.id == id) {
                return problem;
            }
        }
        return null;
    }
}
