package net.dvmn2.nbtmanager.client.mixin;

import net.minecraft.client.gui.widget.TextFieldWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Exposes the end of the selection of a single-line text field.
 *
 * <p>{@code getCursor()} returns only one end of the selection, so the other end is needed to know its range.
 */
@Mixin(TextFieldWidget.class)
public interface TextFieldWidgetAccessor {

    @Accessor("selectionEnd")
    int nbtmanager$getSelectionEnd();
}
