package net.dvmn2.nbtmanager.client.mixin;

import net.minecraft.screen.slot.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Exposes the player slot wrapped by the private creative inventory slot class.
 *
 * <p>The wrapper is indexed by screen handler id, not by inventory index, so the real slot is needed.
 */
@Mixin(targets = "net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen$CreativeSlot")
public interface CreativeSlotAccessor {

    @Accessor("slot")
    Slot nbtmanager$getSlot();
}
