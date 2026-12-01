package net.dvmn2.nbtmanager.client.mixin;

import net.minecraft.client.gui.EditBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Reads and writes the cursor and the other end of the selection of a multi-line text model.
 *
 * <p>The public API only moves the cursor relative to its current position, which cannot express "put the cursor
 * after the text that was just inserted" once the box has been rebuilt from a draft.
 */
@Mixin(EditBox.class)
public interface EditBoxAccessor {

    @Accessor("cursor")
    int nbtmanager$getCursor();

    @Accessor("cursor")
    void nbtmanager$setCursor(int cursor);

    @Accessor("selectionEnd")
    int nbtmanager$getSelectionEnd();

    @Accessor("selectionEnd")
    void nbtmanager$setSelectionEnd(int selectionEnd);
}
