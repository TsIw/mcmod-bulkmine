package io.github.tsiw.bulkmine.platform.neoforge;

import io.github.tsiw.bulkmine.net.BulkMinePayloads;
import io.github.tsiw.bulkmine.platform.Platform;
import java.nio.file.Path;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.network.PacketDistributor;
//? if >=26.1.2 {
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
//?} else
/*import net.neoforged.neoforge.event.level.BlockEvent.BreakEvent;*/

final class NeoForgePlatform implements Platform {
	@Override
	public Path configDir() {
		return FMLPaths.CONFIGDIR.get();
	}

	@Override
	public boolean isShears(final ItemStack stack) {
		//? if >=1.21 {
		return stack.is(Tags.Items.TOOLS_SHEAR);
		//?} else
		/*return stack.is(Tags.Items.TOOLS_SHEARS);*/
	}

	/**
	 * Posts the same event an ordinary break does, for claim mods to cancel.
	 * NeoForge renamed it from BlockEvent.BreakEvent in 26.1.2.
	 */
	@Override
	public boolean mayBreak(
			final ServerLevel level, final ServerPlayer player, final BlockPos pos,
			final BlockState state, final BlockEntity blockEntity) {
		//? if >=26.1.2 {
		BreakBlockEvent event = new BreakBlockEvent(level, pos, state, player);
		//?} else
		/*BreakEvent event = new BreakEvent(level, pos, state, player);*/
		NeoForge.EVENT_BUS.post(event);
		return !event.isCanceled();
	}

	@Override
	public boolean canSendState(final ServerPlayer player) {
		return player.connection.hasChannel(BulkMinePayloads.State.TYPE);
	}

	@Override
	public void sendState(final ServerPlayer player, final boolean enabled, final int cubeSize) {
		PacketDistributor.sendToPlayer(player, new BulkMinePayloads.State(enabled, cubeSize));
	}
}
