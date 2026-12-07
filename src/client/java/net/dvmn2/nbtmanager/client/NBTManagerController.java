package net.dvmn2.nbtmanager.client;

import net.dvmn2.nbtmanager.client.gui.EditorScreen;
import net.dvmn2.nbtmanager.client.network.EditProblem;
import net.dvmn2.nbtmanager.client.network.EditResult;
import net.dvmn2.nbtmanager.client.network.HelloPayload;
import net.dvmn2.nbtmanager.client.network.ItemPayload;
import net.dvmn2.nbtmanager.client.network.NBTManagerProtocol;
import net.dvmn2.nbtmanager.client.network.OpenPayload;
import net.dvmn2.nbtmanager.client.network.PreviewResponsePayload;
import net.dvmn2.nbtmanager.client.network.ResultPayload;
import net.dvmn2.nbtmanager.client.network.Tab;
import net.dvmn2.nbtmanager.client.state.NBTManagerState;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Client logic: decides whether a key press opens the editor and reacts to server messages. Client thread only.
 *
 * <p>The editor is offered only on the creative inventory screen; the server enforces creative mode itself.
 */
public final class NBTManagerController {

    private static final Logger LOGGER = LoggerFactory.getLogger("nbtmanager");
    private static final int MIN_TEXT_LENGTH = 1;
    private static volatile boolean hookDisabled;

    private NBTManagerController() {
    }

    // ---------- Hook failures ----------

    /** Returns true after the key hook failed once; the hook then does nothing until the game restarts. */
    public static boolean isHookDisabled() {
        return hookDisabled;
    }

    /** Called by the key hook when it throws: logs the failure once and switches the hook off. */
    public static void onHookFailure(RuntimeException failure) {
        if (!hookDisabled) {
            hookDisabled = true;
            LOGGER.error("The key hook of NBTManager failed and is disabled until the game restarts", failure);
        }
    }

    // ---------- Input ----------

    /**
     * Called for every key press in a container screen before vanilla handles it.
     *
     * <p>Only the key bound in {@link NBTManagerKeys} opens the editor.
     *
     * @param slot  the slot under the cursor with creative wrappers already removed, or null
     * @param input the key press
     * @return true if the key press was consumed and vanilla must not handle it
     */
    public static boolean onKeyPress(HandledScreen<?> screen, @Nullable Slot slot, KeyInput input) {
        if (slot == null || !(screen instanceof CreativeInventoryScreen) || !NBTManagerKeys.isOpenKey(input)) {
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
        if (NBTManagerState.isOpenPending(slot.getIndex())) {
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
        // The numbers come from the network: bring them into the ranges the editor can work with.
        NBTManagerState.setHello(new NBTManagerState.Hello(payload.tabMask() & Tab.getAllMask(),
                clamp(payload.maxTextLength(), MIN_TEXT_LENGTH, NBTManagerProtocol.MAX_TEXT_CHARS),
                clamp(payload.maxLoreLines(), 1, NBTManagerProtocol.MAX_LORE_LINES),
                clamp(payload.maxEnchantLevel(), 1, NBTManagerProtocol.MAX_ENCHANT_LEVEL)));
    }

    public static void onItem(ItemPayload payload) {
        if (payload.protocol() != NBTManagerProtocol.PROTOCOL) {
            return;
        }
        NBTManagerState.PendingOpen pending = NBTManagerState.takePendingOpen(payload.slot());
        NBTManagerState.Hello hello = NBTManagerState.getHello();
        if (pending == null || hello == null) {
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
            editor.onResult(result, problemText(payload));
        }
    }

    /** Builds the message of the reason the server gave, or null when it gave none. */
    private static @Nullable Text problemText(ResultPayload payload) {
        if (payload.problemId() == 0) {
            return null;
        }
        EditProblem problem = EditProblem.fromId(payload.problemId());
        if (problem == null) {
            return Text.translatable("nbtmanager.problem.unknown");
        }
        return Text.translatable(problem.getTranslationKey(), payload.args().toArray());
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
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
