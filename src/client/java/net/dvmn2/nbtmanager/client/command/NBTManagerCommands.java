package net.dvmn2.nbtmanager.client.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.dvmn2.nbtmanager.client.NBTManagerConfig;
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
 * ├── status
 * └── modifier
 *     ├── alt
 *     ├── ctrl
 *     └── shift
 * </pre>
 */
public final class NBTManagerCommands {

    private static final String ROOT = "nbtm";

    private NBTManagerCommands() {
    }

    /** Registers the command tree. */
    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        LiteralArgumentBuilder<FabricClientCommandSource> modifier = ClientCommandManager.literal("modifier");
        for (String name : NBTManagerConfig.MODIFIERS) {
            modifier.then(ClientCommandManager.literal(name)
                    .executes(ctx -> setModifier(ctx.getSource(), name)));
        }
        dispatcher.register(ClientCommandManager.literal(ROOT)
                .then(ClientCommandManager.literal("on").executes(ctx -> setEnabled(ctx.getSource(), true)))
                .then(ClientCommandManager.literal("off").executes(ctx -> setEnabled(ctx.getSource(), false)))
                .then(ClientCommandManager.literal("status").executes(ctx -> status(ctx.getSource())))
                .then(modifier));
    }

    private static int setEnabled(FabricClientCommandSource source, boolean enabled) {
        NBTManagerConfig.get().enabled = enabled;
        NBTManagerConfig.save();
        source.sendFeedback(Text.translatable(enabled ? "nbtmanager.command.on" : "nbtmanager.command.off"));
        return Command.SINGLE_SUCCESS;
    }

    private static int setModifier(FabricClientCommandSource source, String modifier) {
        NBTManagerConfig.get().modifier = modifier;
        NBTManagerConfig.save();
        source.sendFeedback(Text.translatable("nbtmanager.command.modifier", modifier));
        return Command.SINGLE_SUCCESS;
    }

    private static int status(FabricClientCommandSource source) {
        NBTManagerConfig config = NBTManagerConfig.get();
        Text state = Text.translatable(config.enabled ? "nbtmanager.toggle.on" : "nbtmanager.toggle.off");
        source.sendFeedback(Text.translatable("nbtmanager.command.status", state, config.modifier));
        return Command.SINGLE_SUCCESS;
    }
}
