package io.github.tsiw.bulkmine.platform.forge;

import io.github.tsiw.bulkmine.net.BulkMinePayloads;
import io.github.tsiw.bulkmine.platform.Platform;
import java.nio.file.Path;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.level.BlockEvent;
//? if >=1.21.6 {
import net.minecraftforge.common.util.Result;
//?}
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.loading.FMLPaths;

final class ForgePlatform implements Platform {
	@Override
	public Path configDir() {
		return FMLPaths.CONFIGDIR.get();
	}

	@Override
	public boolean isShears(final ItemStack stack) {
		//? if >=1.21.1 {
		return stack.is(Tags.Items.TOOLS_SHEAR);
		//?} else
		/*return stack.is(Tags.Items.SHEARS);*/
	}

	/** Posts the same event an ordinary break does, for claim mods to cancel. */
	@Override
	public boolean mayBreak(
			final ServerLevel level, final ServerPlayer player, final BlockPos pos,
			final BlockState state, final BlockEntity blockEntity) {
		//? if >=1.21.6 {
		BlockEvent.BreakEvent event = new BlockEvent.BreakEvent(level, pos, state, player, Result.DEFAULT);
		return !BlockEvent.BreakEvent.BUS.post(event);
		//?} else {
		/*BlockEvent.BreakEvent event = new BlockEvent.BreakEvent(level, pos, state, player);
		return !MinecraftForge.EVENT_BUS.post(event);
		*///?}
	}

	@Override
	public boolean canSendState(final ServerPlayer player) {
		//? if >=1.20.2 {
		return ForgeNetwork.isPresent(player.connection.getConnection());
		//?} else
		/*return ForgeNetwork.isPresent(player.connection.connection);*/
	}

	@Override
	public void sendState(final ServerPlayer player, final boolean enabled, final int cubeSize) {
		ForgeNetwork.sendToPlayer(player, new BulkMinePayloads.State(enabled, cubeSize));
	}

	@Override
	public boolean canSendDial(final ServerPlayer player) {
		//? if >=1.20.2 {
		return ForgeNetwork.isDialPresent(player.connection.getConnection());
		//?} else
		/*return ForgeNetwork.isDialPresent(player.connection.connection);*/
	}

	@Override
	public void sendDial(final ServerPlayer player, final BulkMinePayloads.DialState state) {
		ForgeNetwork.sendDialToPlayer(player, state);
	}
}
