package net.dvmn2.nbtmanager.client;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

/**
 * Key bindings of the mod, shown in the Controls screen.
 *
 * <p>The default key is Enter. Space is avoided on purpose: NBTEditor consumes Space with any modifier before
 * this mod sees it. Like every vanilla key binding, the key is matched regardless of held modifiers.
 */
public final class NBTManagerKeys {

    private static KeyBinding open;

    private NBTManagerKeys() {
    }

    /** Registers the key bindings; called once from the entry point. */
    public static void register() {
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("nbtmanager", "main"));
        open = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("nbtmanager.key.open", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_ENTER, category));
    }

    /** Returns true if the key press matches the key that opens the editor. */
    public static boolean isOpenKey(KeyInput input) {
        return open != null && open.matchesKey(input);
    }

    /** Returns the localized name of the key that opens the editor. */
    public static Text openKeyName() {
        return open != null ? open.getBoundKeyLocalizedText() : Text.empty();
    }
}
