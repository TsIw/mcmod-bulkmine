package io.github.tsiw.bulkmine.platform.neoforge;

import io.github.tsiw.bulkmine.BulkMine;
import io.github.tsiw.bulkmine.net.BulkMinePayloads;
import io.github.tsiw.bulkmine.platform.Platform;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * NeoForge's way into {@link BulkMine}. Breaks are picked up by
 * {@link io.github.tsiw.bulkmine.mixin.ServerPlayerGameModeMixin}, because
 * NeoForge has no event for after a block is gone.
 */
@Mod(BulkMine.MOD_ID)
public class NeoForgeEntrypoint {
	public NeoForgeEntrypoint(final IEventBus modBus) {
		Platform.install(new NeoForgePlatform());
		BulkMine.init();

		modBus.addListener(NeoForgeEntrypoint::registerPayloads);

		NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent event) -> BulkMine.onServerStarting(event.getServer()));
		NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> BulkMine.onServerStopped(event.getServer()));
		NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
			if (event.getEntity() instanceof ServerPlayer player) {
				BulkMine.onPlayerJoin(player);
			}
		});
		NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
			if (event.getEntity() instanceof ServerPlayer player) {
				BulkMine.onPlayerLeave(player);
			}
		});
		NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) ->
				BulkMine.registerCommands(event.getDispatcher(), event.getBuildContext()));
	}

	/**
	 * Optional, so a client or server without the mod can still connect; the
	 * HUD then says the server does not support it.
	 */
	private static void registerPayloads(final RegisterPayloadHandlersEvent event) {
		event.registrar("1").optional()
				.playToServer(BulkMinePayloads.ToggleRequest.TYPE, BulkMinePayloads.ToggleRequest.CODEC,
						(payload, context) -> {
							if (context.player() instanceof ServerPlayer player) {
								BulkMine.onToggleRequest(player);
							}
						})
				.playToClient(BulkMinePayloads.State.TYPE, BulkMinePayloads.State.CODEC,
						(payload, context) -> NeoForgeClientEntrypoint.onState(payload));
	}
}
