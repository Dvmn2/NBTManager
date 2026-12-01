package net.dvmn2.nbtmanager.client.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import net.dvmn2.nbtmanager.client.NBTManagerConfig;
import net.dvmn2.nbtmanager.client.NBTManagerKeys;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.text.Text;

/**
 * Client commands of the mod.
 *
 * <pre>
 * /nbtm
 * ├── on
 * ├── off
 * └── status
 * </pre>
 */
public final class NBTManagerCommands {

    private static final String ROOT = "nbtm";

    private NBTManagerCommands() {
    }

    /** Registers the command tree. */
    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        dispatcher.register(ClientCommandManager.literal(ROOT)
                .then(ClientCommandManager.literal("on").executes(ctx -> setEnabled(ctx.getSource(), true)))
                .then(ClientCommandManager.literal("off").executes(ctx -> setEnabled(ctx.getSource(), false)))
                .then(ClientCommandManager.literal("status").executes(ctx -> status(ctx.getSource()))));
    }

    private static int setEnabled(FabricClientCommandSource source, boolean enabled) {
        NBTManagerConfig.get().enabled = enabled;
        NBTManagerConfig.save();
        source.sendFeedback(Text.translatable(enabled ? "nbtmanager.command.on" : "nbtmanager.command.off"));
        return Command.SINGLE_SUCCESS;
    }

    private static int status(FabricClientCommandSource source) {
        NBTManagerConfig config = NBTManagerConfig.get();
        Text state = Text.translatable(config.enabled ? "nbtmanager.toggle.on" : "nbtmanager.toggle.off");
        source.sendFeedback(Text.translatable("nbtmanager.command.status", state, NBTManagerKeys.openKeyName()));
        return Command.SINGLE_SUCCESS;
    }
}
