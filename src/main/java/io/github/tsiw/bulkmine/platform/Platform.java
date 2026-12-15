package io.github.tsiw.bulkmine.platform;

import io.github.tsiw.bulkmine.net.BulkMinePayloads;
import java.nio.file.Path;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What the shared code needs from the mod loader. Each loader's entry point
 * installs its own before anything else runs; everything outside
 * {@code platform.<loader>} talks to the loader only through here.
 */
public interface Platform {
	/** Where config files go: {@code config/} in the game directory. */
	Path configDir();

	/** Whether this item is shears, by the loader's own tag for them. */
	boolean isShears(ItemStack stack);

	/**
	 * Gives protection mods and claim plugins the veto they get on an
	 * ordinary break, for one of the extra blocks a swing takes.
	 */
	boolean mayBreak(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state, BlockEntity blockEntity);

	/** Whether this player's client has the mod, and so can be told the state. */
	boolean canSendState(ServerPlayer player);

	/** Tells the client the toggle state its HUD shows. */
	void sendState(ServerPlayer player, boolean enabled, int cubeSize);

	/** Whether this player's client has the dial, and so can be told where things stand. */
	boolean canSendDial(ServerPlayer player);

	/** Answers a dial request. */
	void sendDial(ServerPlayer player, BulkMinePayloads.DialState state);

	static Platform get() {
		return Holder.platform;
	}

	static void install(final Platform platform) {
		Holder.platform = platform;
	}

	final class Holder {
		private Holder() {
		}

		private static Platform platform;
	}
}
