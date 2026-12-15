package io.github.tsiw.bulkmine.platform.fabric;

import io.github.tsiw.bulkmine.BulkMine;
import io.github.tsiw.bulkmine.mining.BreakHandler;
import io.github.tsiw.bulkmine.net.BulkMinePayloads;
import io.github.tsiw.bulkmine.platform.Platform;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
//? if >=1.20.5 {
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
//?}
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

/** Fabric's way into {@link BulkMine}. */
public class FabricEntrypoint implements ModInitializer {
	@Override
	public void onInitialize() {
		Platform.install(new FabricPlatform());
		BulkMine.init();
		// BulkMine 1.3, which kept settings in attachments, only ever ran on 26.x.
		//? if >=26.1 {
		LegacySettings.init();
		//?}

		ServerLifecycleEvents.SERVER_STARTING.register(BulkMine::onServerStarting);
		ServerLifecycleEvents.SERVER_STOPPED.register(BulkMine::onServerStopped);

		// Typed payloads from 1.20.5; plain channels and byte buffers before.
		//? if >=26.1 {
		PayloadTypeRegistry.serverboundPlay().register(
				BulkMinePayloads.ToggleRequest.TYPE, BulkMinePayloads.ToggleRequest.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(
				BulkMinePayloads.State.TYPE, BulkMinePayloads.State.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(
				BulkMinePayloads.DialRequest.TYPE, BulkMinePayloads.DialRequest.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(
				BulkMinePayloads.DialState.TYPE, BulkMinePayloads.DialState.CODEC);
		//?} else if >=1.20.5 {
		/*PayloadTypeRegistry.playC2S().register(
				BulkMinePayloads.ToggleRequest.TYPE, BulkMinePayloads.ToggleRequest.CODEC);
		PayloadTypeRegistry.playS2C().register(
				BulkMinePayloads.State.TYPE, BulkMinePayloads.State.CODEC);
		PayloadTypeRegistry.playC2S().register(
				BulkMinePayloads.DialRequest.TYPE, BulkMinePayloads.DialRequest.CODEC);
		PayloadTypeRegistry.playS2C().register(
				BulkMinePayloads.DialState.TYPE, BulkMinePayloads.DialState.CODEC);
		*///?}
		//? if >=1.20.5 {
		ServerPlayNetworking.registerGlobalReceiver(
				BulkMinePayloads.ToggleRequest.TYPE, (payload, context) -> BulkMine.onToggleRequest(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(
				BulkMinePayloads.DialRequest.TYPE, (payload, context) -> BulkMine.onDialRequest(context.player(), payload));
		//?} else {
		/*ServerPlayNetworking.registerGlobalReceiver(BulkMinePayloads.TOGGLE_REQUEST_ID,
				(server, player, handler, buffer, sender) -> server.execute(() -> BulkMine.onToggleRequest(player)));
		ServerPlayNetworking.registerGlobalReceiver(BulkMinePayloads.DIAL_REQUEST_ID, (server, player, handler, buffer, sender) -> {
			BulkMinePayloads.DialRequest payload = BulkMinePayloads.DialRequest.read(buffer);
			server.execute(() -> BulkMine.onDialRequest(player, payload));
		});
		*///?}

		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			//? if >=26.1 {
			LegacySettings.migrate(handler.getPlayer());
			//?}
			BulkMine.onPlayerJoin(handler.getPlayer());
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> BulkMine.onPlayerLeave(handler.getPlayer()));

		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> {
			BreakHandler.beforeBreak(level, player, pos, state, blockEntity);
			return true;
		});
		PlayerBlockBreakEvents.AFTER.register(BreakHandler::afterBreak);

		CommandRegistrationCallback.EVENT.register(
				(dispatcher, context, environment) -> BulkMine.registerCommands(dispatcher, context));
	}
}
