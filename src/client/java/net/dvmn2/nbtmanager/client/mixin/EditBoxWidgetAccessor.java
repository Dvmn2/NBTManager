package net.dvmn2.nbtmanager.client.mixin;

import net.minecraft.client.gui.EditBox;
import net.minecraft.client.gui.widget.EditBoxWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Exposes the text model behind a multi-line text box.
 *
 * <p>The widget keeps the cursor and the selection in a private {@code EditBox}; there is no public getter.
 */
@Mixin(EditBoxWidget.class)
public interface EditBoxWidgetAccessor {

    @Accessor("editBox")
    EditBox nbtmanager$getEditBox();
}
