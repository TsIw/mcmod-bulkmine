package io.github.tsiw.bulkmine.platform.forge;

import io.github.tsiw.bulkmine.BulkMine;
import io.github.tsiw.bulkmine.platform.Platform;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

/**
 * Forge's way into {@link BulkMine}. Breaks are picked up by
 * {@link io.github.tsiw.bulkmine.mixin.ServerPlayerGameModeMixin}, because
 * Forge has no event for after a block is gone.
 */
@Mod(BulkMine.MOD_ID)
public class ForgeEntrypoint {
	// Forge hands the loading context to the constructor from 1.21.1; before,
	// the constructor takes nothing and asks for it.
	//? if >=1.21.1 {
	public ForgeEntrypoint(final FMLJavaModLoadingContext context) {
	//?} else {
	/*public ForgeEntrypoint() {
		FMLJavaModLoadingContext context = FMLJavaModLoadingContext.get();
	*///?}
		Platform.install(new ForgePlatform());
		BulkMine.init();
		ForgeNetwork.init();

		// About to start rather than starting: Forge's game test server only
		// fires the first.
		// Each event has its own bus from 1.21.6 (EventBus 7); one shared bus
		// before.
		//? if >=1.21.6 {
		ServerAboutToStartEvent.BUS.addListener(event -> BulkMine.onServerStarting(event.getServer()));
		ServerStoppedEvent.BUS.addListener(event -> BulkMine.onServerStopped(event.getServer()));
		PlayerEvent.PlayerLoggedInEvent.BUS.addListener(event -> {
			if (event.getEntity() instanceof ServerPlayer player) {
				BulkMine.onPlayerJoin(player);
			}
		});
		PlayerEvent.PlayerLoggedOutEvent.BUS.addListener(event -> {
			if (event.getEntity() instanceof ServerPlayer player) {
				BulkMine.onPlayerLeave(player);
			}
		});
		RegisterCommandsEvent.BUS.addListener(event ->
				BulkMine.registerCommands(event.getDispatcher(), event.getBuildContext()));
		//?} else {
		/*MinecraftForge.EVENT_BUS.addListener((ServerAboutToStartEvent event) -> BulkMine.onServerStarting(event.getServer()));
		// Forge 1.21's game test server never fires the one above.
		MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.server.ServerStartingEvent event) ->
				BulkMine.onServerStarting(event.getServer()));
		MinecraftForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> BulkMine.onServerStopped(event.getServer()));
		MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
			if (event.getEntity() instanceof ServerPlayer player) {
				BulkMine.onPlayerJoin(player);
			}
		});
		MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
			if (event.getEntity() instanceof ServerPlayer player) {
				BulkMine.onPlayerLeave(player);
			}
		});
		MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent event) ->
				BulkMine.registerCommands(event.getDispatcher(), event.getBuildContext()));
		*///?}

		if (FMLEnvironment.dist.isClient()) {
			ForgeClient.init(context);
		}
	}
}
