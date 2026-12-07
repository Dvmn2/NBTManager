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
    ITEM_UNREADABLE(35, "item_unreadable");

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
