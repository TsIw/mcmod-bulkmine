package io.github.tsiw.bulkmine.platform.fabric;

import io.github.tsiw.bulkmine.net.BulkMinePayloads;
import io.github.tsiw.bulkmine.platform.Platform;
import java.nio.file.Path;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
//? if >=1.20.5 {
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalItemTags;
//?} else
/*import net.fabricmc.fabric.api.tag.convention.v1.ConventionalItemTags;*/
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

final class FabricPlatform implements Platform {
	@Override
	public Path configDir() {
		return FabricLoader.getInstance().getConfigDir();
	}

	@Override
	public boolean isShears(final ItemStack stack) {
		//? if >=1.21 {
		return stack.is(ConventionalItemTags.SHEAR_TOOLS);
		//?} else if >=1.20.5 {
		/*return stack.is(ConventionalItemTags.SHEARS_TOOLS);
		*///?} else
		/*return stack.is(ConventionalItemTags.SHEARS);*/
	}

	/**
	 * Fires the same event an ordinary break does. Never AFTER for these: the
	 * re-entry guard in BreakHandler would ignore it anyway.
	 */
	@Override
	public boolean mayBreak(
			final ServerLevel level, final ServerPlayer player, final BlockPos pos,
			final BlockState state, final BlockEntity blockEntity) {
		return PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(level, player, pos, state, blockEntity);
	}

	@Override
	public boolean canSendState(final ServerPlayer player) {
		//? if >=1.20.5 {
		return ServerPlayNetworking.canSend(player, BulkMinePayloads.State.TYPE);
		//?} else
		/*return ServerPlayNetworking.canSend(player, BulkMinePayloads.STATE_ID);*/
	}

	@Override
	public void sendState(final ServerPlayer player, final boolean enabled, final int cubeSize) {
		//? if >=1.20.5 {
		ServerPlayNetworking.send(player, new BulkMinePayloads.State(enabled, cubeSize));
		//?} else {
		/*net.minecraft.network.FriendlyByteBuf buffer = net.fabricmc.fabric.api.networking.v1.PacketByteBufs.create();
		new BulkMinePayloads.State(enabled, cubeSize).write(buffer);
		ServerPlayNetworking.send(player, BulkMinePayloads.STATE_ID, buffer);
		*///?}
	}

	@Override
	public boolean canSendDial(final ServerPlayer player) {
		//? if >=1.20.5 {
		return ServerPlayNetworking.canSend(player, BulkMinePayloads.DialState.TYPE);
		//?} else
		/*return ServerPlayNetworking.canSend(player, BulkMinePayloads.DIAL_STATE_ID);*/
	}

	@Override
	public void sendDial(final ServerPlayer player, final BulkMinePayloads.DialState state) {
		//? if >=1.20.5 {
		ServerPlayNetworking.send(player, state);
		//?} else {
		/*net.minecraft.network.FriendlyByteBuf buffer = net.fabricmc.fabric.api.networking.v1.PacketByteBufs.create();
		state.write(buffer);
		ServerPlayNetworking.send(player, BulkMinePayloads.DIAL_STATE_ID, buffer);
		*///?}
	}
}
