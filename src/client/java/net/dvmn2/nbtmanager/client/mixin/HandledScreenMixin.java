package net.dvmn2.nbtmanager.client.mixin;

import net.dvmn2.nbtmanager.client.NBTManagerController;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.screen.slot.Slot;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hands key presses to the controller before vanilla handles them.
 *
 * <p>Fabric's screen keyboard event does not expose the hovered slot, so one injector reads it here.
 * On the creative inventory tab the hovered slot is unwrapped first, so the controller always sees the
 * real player inventory slot and its inventory index.
 */
@Mixin(HandledScreen.class)
public abstract class HandledScreenMixin {

    @Shadow
    @Nullable
    protected Slot focusedSlot;

    @Inject(
            method = "keyPressed(Lnet/minecraft/client/input/KeyInput;)Z",
            at = @At("HEAD"),
            cancellable = true)
    private void nbtmanager$onKeyPressed(KeyInput input, CallbackInfoReturnable<Boolean> cir) {
        Slot slot = focusedSlot;
        if (slot instanceof CreativeSlotAccessor wrapper) {
            // The creative inventory tab wraps player slots and numbers them by screen handler id.
            slot = wrapper.nbtmanager$getSlot();
        }
        boolean handled = NBTManagerController.onKeyPress((HandledScreen<?>) (Object) this, slot,
                input.key(), input.hasAlt(), input.hasCtrl(), input.hasShift());
        if (handled) {
            cir.setReturnValue(true);
        }
    }
}
