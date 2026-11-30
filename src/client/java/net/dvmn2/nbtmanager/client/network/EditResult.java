package net.dvmn2.nbtmanager.client.network;

import org.jetbrains.annotations.Nullable;

/** Outcome of an open or save request. The numeric ids are part of the protocol; never renumber. */
public enum EditResult {
    SUCCESS(0, "success"),
    NO_PERMISSION(1, "no_permission"),
    STALE(2, "stale"),
    INVALID_SLOT(3, "invalid_slot"),
    EMPTY_ITEM(4, "empty_item"),
    INVALID_DATA(5, "invalid_data"),
    CANCELLED(6, "cancelled"),
    NOT_CREATIVE(7, "not_creative");

    private final int id;
    private final String name;

    EditResult(int id, String name) {
        this.id = id;
        this.name = name;
    }

    public String getTranslationKey() {
        return "nbtmanager.result." + name;
    }

    /** Returns the result with the given wire id, or null if unknown. */
    public static @Nullable EditResult fromId(int id) {
        for (EditResult result : values()) {
            if (result.id == id) {
                return result;
            }
        }
        return null;
    }
}
