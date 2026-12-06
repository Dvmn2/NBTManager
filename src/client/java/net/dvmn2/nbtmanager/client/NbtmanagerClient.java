package net.dvmn2.nbtmanager.client;

import net.dvmn2.nbtmanager.client.command.NBTManagerCommands;
import net.dvmn2.nbtmanager.client.network.HelloPayload;
import net.dvmn2.nbtmanager.client.network.ItemPayload;
import net.dvmn2.nbtmanager.client.network.OpenPayload;
import net.dvmn2.nbtmanager.client.network.PreviewRequestPayload;
import net.dvmn2.nbtmanager.client.network.PreviewResponsePayload;
import net.dvmn2.nbtmanager.client.network.ResultPayload;
import net.dvmn2.nbtmanager.client.network.SavePayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

/** Client entry point: registers key bindings, payloads, receivers, the disconnect hook and commands. */
public final class NBTManagerClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        NBTManagerKeys.register();

        PayloadTypeRegistry.playC2S().register(OpenPayload.ID, OpenPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(SavePayload.ID, SavePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(PreviewRequestPayload.ID, PreviewRequestPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(HelloPayload.ID, HelloPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ItemPayload.ID, ItemPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ResultPayload.ID, ResultPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(PreviewResponsePayload.ID, PreviewResponsePayload.CODEC);

        ClientPlayNetworking.registerGlobalReceiver(HelloPayload.ID, (payload, context) ->
                context.client().execute(() -> NBTManagerController.onHello(payload)));
        ClientPlayNetworking.registerGlobalReceiver(ItemPayload.ID, (payload, context) ->
                context.client().execute(() -> NBTManagerController.onItem(payload)));
        ClientPlayNetworking.registerGlobalReceiver(ResultPayload.ID, (payload, context) ->
                context.client().execute(() -> NBTManagerController.onResult(payload)));
        ClientPlayNetworking.registerGlobalReceiver(PreviewResponsePayload.ID, (payload, context) ->
                context.client().execute(() -> NBTManagerController.onPreview(payload)));

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> NBTManagerController.clear());
        // The config is written on a worker thread; make sure the last write is on disk before the game exits.
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> NBTManagerConfig.flush());
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                NBTManagerCommands.register(dispatcher));
    }
}
