package io.github.tsiw.bulkmine;

import io.github.tsiw.bulkmine.command.BulkMineCommand;
import io.github.tsiw.bulkmine.config.ConfigManager;
import io.github.tsiw.bulkmine.dial.DialRequests;
import io.github.tsiw.bulkmine.mining.BreakHandler;
import io.github.tsiw.bulkmine.net.BulkMinePayloads;
import io.github.tsiw.bulkmine.registry.BlockWhitelist;
import io.github.tsiw.bulkmine.registry.ToolRegistry;
import io.github.tsiw.bulkmine.state.PlayerSettings;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The mod's life cycle, shared by every loader. Each loader's entry point
 * installs its {@link io.github.tsiw.bulkmine.platform.Platform}, calls
 * {@link #init()}, and forwards the events below from its own event system.
 */
public final class BulkMine {
	private BulkMine() {
	}

	public static final String MOD_ID = "bulkmine";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static void init() {
		ConfigManager.load();
		LOGGER.info("BulkMine ready");
	}

	/**
	 * Resolving the config's item and block ids has to wait for the
	 * registries to be populated. Doing it at mod init would race other mods'
	 * initialisers, which silently dropped their tools on every restart.
	 */
	/**
	 * Once per server start. A loader may report the start more than once
	 * (Forge before 1.21.6 is hooked at two points, since its game test
	 * server skips the first), so a second call does nothing.
	 */
	public static void onServerStarting(final MinecraftServer server) {
		if (PlayerSettings.isOpen()) {
			return;
		}
		ToolRegistry.reload(ConfigManager.get());
		BlockWhitelist.reload(ConfigManager.get());
		PlayerSettings.open(server);
	}

	public static void onServerStopped(final MinecraftServer server) {
		PlayerSettings.close();
	}

	/** Tell a joining client where it stands, so the HUD is right immediately. */
	public static void onPlayerJoin(final ServerPlayer player) {
		PlayerSettings.sync(player);
		VersionCheck.onJoin(player);
	}

	public static void onPlayerLeave(final ServerPlayer player) {
		BreakHandler.forget(player);
		PlayerSettings.forget(player);
		VersionCheck.forget(player);
	}

	public static void onToggleRequest(final ServerPlayer player) {
		PlayerSettings.cycle(player);
	}

	public static void onDialRequest(final ServerPlayer player, final BulkMinePayloads.DialRequest request) {
		DialRequests.handle(player, request);
	}

	public static void registerCommands(
			final CommandDispatcher<CommandSourceStack> dispatcher, final CommandBuildContext context) {
		BulkMineCommand.register(dispatcher, context);
	}

	public static Identifier id(final String path) {
		//? if >=1.21 {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
		//?} else
		/*return new Identifier(MOD_ID, path);*/
	}
}
