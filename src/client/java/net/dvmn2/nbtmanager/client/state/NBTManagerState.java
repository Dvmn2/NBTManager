package net.dvmn2.nbtmanager.client.state;

import net.minecraft.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Client-side state received from the server or created by a click. Changed only on the client thread;
 * published as immutable snapshots, so other threads may read it. Server data is visual only: the server
 * re-checks every request.
 */
public final class NBTManagerState {

    private static final long OPEN_TIMEOUT_NANOS = 3_000_000_000L;

    /**
     * What the server announced.
     *
     * @param tabMask         tabs the player may use
     * @param maxTextLength   characters per name or lore line
     * @param maxLoreLines    lore line limit
     * @param maxEnchantLevel highest enchantment level
     */
    public record Hello(int tabMask, int maxTextLength, int maxLoreLines, int maxEnchantLevel) {
    }

    /**
     * An open request waiting for the server's answer.
     *
     * @param slot       the requested inventory slot
     * @param stack      copy of the client's item in that slot, the base of the preview
     * @param deadlineNanos {@link System#nanoTime()} after which the request is forgotten
     */
    public record PendingOpen(int slot, ItemStack stack, long deadlineNanos) {
    }

    private static volatile @Nullable Hello hello;
    private static volatile @Nullable PendingOpen pendingOpen;

    private NBTManagerState() {
    }

    public static @Nullable Hello getHello() {
        return hello;
    }

    public static void setHello(@Nullable Hello value) {
        hello = value;
    }

    /** Returns true while an open request for this slot is waiting for the server. */
    public static boolean isOpenPending(int slot) {
        PendingOpen pending = pendingOpen;
        return pending != null && pending.slot() == slot && System.nanoTime() - pending.deadlineNanos() < 0;
    }

    public static void markOpenPending(int slot, ItemStack stack) {
        pendingOpen = new PendingOpen(slot, stack, System.nanoTime() + OPEN_TIMEOUT_NANOS);
    }

    /** Returns the waiting open request and forgets it. */
    public static @Nullable PendingOpen takePendingOpen() {
        PendingOpen pending = pendingOpen;
        pendingOpen = null;
        return pending;
    }

    /**
     * Returns the waiting open request and forgets it, but only if it is for this slot. An answer for an earlier
     * request leaves the newer one waiting.
     */
    public static @Nullable PendingOpen takePendingOpen(int slot) {
        PendingOpen pending = pendingOpen;
        if (pending == null || pending.slot() != slot) {
            return null;
        }
        pendingOpen = null;
        return pending;
    }

    /** Forgets everything; called when the connection ends. */
    public static void clear() {
        hello = null;
        pendingOpen = null;
    }
}
