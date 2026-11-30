package net.dvmn2.nbtmanager.client;

import net.dvmn2.nbtmanager.client.gui.EditorScreen;
import net.dvmn2.nbtmanager.client.network.EditResult;
import net.dvmn2.nbtmanager.client.network.HelloPayload;
import net.dvmn2.nbtmanager.client.network.ItemPayload;
import net.dvmn2.nbtmanager.client.network.NBTManagerProtocol;
import net.dvmn2.nbtmanager.client.network.OpenPayload;
import net.dvmn2.nbtmanager.client.network.PreviewResponsePayload;
import net.dvmn2.nbtmanager.client.network.ResultPayload;
import net.dvmn2.nbtmanager.client.state.NBTManagerState;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * Client logic: decides whether a key press opens the editor and reacts to server messages. Client thread only.
 *
 * <p>The editor is offered only on the creative inventory screen; the server enforces creative mode itself.
 */
public final class NBTManagerController {

    /** GLFW key code that, together with Ctrl, opens the editor for the hovered slot. */
    private static final int OPEN_KEY = GLFW.GLFW_KEY_SPACE;

    private NBTManagerController() {
    }

    // ---------- Input ----------

    /**
     * Called for every key press in a container screen before vanilla handles it.
     *
     * <p>Only Ctrl+Space opens the editor; combinations with Alt or Shift are left to the game.
     *
     * @param slot the slot under the cursor with creative wrappers already removed, or null
     * @param key  GLFW key code
     * @return true if the key press was consumed and vanilla must not handle it
     */
    public static boolean onKeyPress(HandledScreen<?> screen, @Nullable Slot slot, int key,
            boolean alt, boolean ctrl, boolean shift) {
        if (slot == null || key != OPEN_KEY || !ctrl || alt || shift || !(screen instanceof CreativeInventoryScreen)) {
            return false;
        }
        if (!NBTManagerConfig.get().enabled) {
            return false;
        }
        NBTManagerState.Hello hello = NBTManagerState.getHello();
        boolean available = hello != null && hello.tabMask() != 0 && ClientPlayNetworking.canSend(OpenPayload.ID);
        ItemStack stack = slot.getStack();
        if (!available || !(slot.inventory instanceof PlayerInventory) || stack.isEmpty()) {
            return false;
        }
        if (NBTManagerState.isOpenPending()) {
            return true;
        }
        NBTManagerState.markOpenPending(slot.getIndex(), stack.copy());
        ClientPlayNetworking.send(new OpenPayload(NBTManagerProtocol.PROTOCOL, slot.getIndex()));
        return true;
    }

    // ---------- Server messages ----------

    public static void onHello(HelloPayload payload) {
        if (payload.protocol() != NBTManagerProtocol.PROTOCOL) {
            return;
        }
        NBTManagerState.setHello(new NBTManagerState.Hello(payload.tabMask(), payload.maxTextLength(),
                payload.maxLoreLines(), payload.maxEnchantLevel()));
    }

    public static void onItem(ItemPayload payload) {
        NBTManagerState.PendingOpen pending = NBTManagerState.takePendingOpen();
        NBTManagerState.Hello hello = NBTManagerState.getHello();
        if (payload.protocol() != NBTManagerProtocol.PROTOCOL || pending == null || hello == null
                || pending.slot() != payload.slot()) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        Screen parent = client.currentScreen instanceof CreativeInventoryScreen ? client.currentScreen : null;
        client.setScreen(new EditorScreen(parent, payload, pending.stack(), hello));
    }

    public static void onResult(ResultPayload payload) {
        if (payload.protocol() != NBTManagerProtocol.PROTOCOL) {
            return;
        }
        NBTManagerState.takePendingOpen();
        EditResult result = EditResult.fromId(payload.resultId());
        if (result != null && MinecraftClient.getInstance().currentScreen instanceof EditorScreen editor) {
            editor.onResult(result, payload.detail());
        }
    }

    public static void onPreview(PreviewResponsePayload payload) {
        if (payload.protocol() == NBTManagerProtocol.PROTOCOL
                && MinecraftClient.getInstance().currentScreen instanceof EditorScreen editor) {
            editor.onPreviewResponse(payload);
        }
    }

    /** Forgets all server state; called when the connection ends. */
    public static void clear() {
        NBTManagerState.clear();
    }
}
