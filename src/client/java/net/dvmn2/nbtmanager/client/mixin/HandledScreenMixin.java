package net.dvmn2.nbtmanager.client.mixin;

import net.dvmn2.nbtmanager.client.NBTManagerController;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.slot.Slot;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hands slot clicks to the controller before vanilla handles them.
 *
 * <p>Fabric's screen mouse event does not expose the hovered slot, so one injector reads it here.
 */
@Mixin(HandledScreen.class)
public abstract class HandledScreenMixin {

    @Shadow
    @Nullable
    protected Slot focusedSlot;

    @Inject(
            method = "mouseClicked(Lnet/minecraft/client/gui/Click;Z)Z",
            at = @At("HEAD"),
            cancellable = true)
    private void nbtmanager$onMouseClicked(Click click, boolean doubled, CallbackInfoReturnable<Boolean> cir) {
        boolean handled = NBTManagerController.onSlotClick((HandledScreen<?>) (Object) this, focusedSlot,
                click.button(), click.hasAlt(), click.hasCtrl(), click.hasShift());
        if (handled) {
            cir.setReturnValue(true);
        }
    }
}
