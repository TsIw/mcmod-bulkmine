package io.github.tsiw.bulkmine.platform.forge;

import io.github.tsiw.bulkmine.BulkMine;
import io.github.tsiw.bulkmine.platform.Platform;
import net.minecraft.server.level.ServerPlayer;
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
	public ForgeEntrypoint(final FMLJavaModLoadingContext context) {
		Platform.install(new ForgePlatform());
		BulkMine.init();
		ForgeNetwork.init();

		// About to start rather than starting: Forge's game test server only
		// fires the first.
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

		if (FMLEnvironment.dist.isClient()) {
			ForgeClient.init(context);
		}
	}
}
