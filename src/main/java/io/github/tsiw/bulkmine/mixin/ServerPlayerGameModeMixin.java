package io.github.tsiw.bulkmine.mixin;

import io.github.tsiw.bulkmine.mining.BreakHandler;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The before and after of a player breaking a block, on Forge and NeoForge.
 * Neither has an event for after the block is gone, which is when a bulk
 * break has to happen; Fabric's own events do the same job there, and this
 * class is not part of the Fabric build.
 */
@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin {
	@Shadow
	protected ServerLevel level;

	@Shadow
	@Final
	protected ServerPlayer player;

	/**
	 * What was there before each break in progress. A stack, in case another
	 * mod breaks a block for this player from inside a break.
	 */
	@Unique
	private final Deque<Before> bulkmine$before = new ArrayDeque<>();

	@Unique
	private record Before(BlockState state, BlockEntity blockEntity) {
	}

	@Inject(method = "destroyBlock", at = @At("HEAD"))
	private void bulkmine$beforeBreak(final BlockPos pos, final CallbackInfoReturnable<Boolean> cir) {
		BlockState state = level.getBlockState(pos);
		BlockEntity blockEntity = level.getBlockEntity(pos);
		bulkmine$before.push(new Before(state, blockEntity));
		BreakHandler.beforeBreak(level, player, pos, state, blockEntity);
	}

	/**
	 * Only once the block has really gone: a break can report success
	 * without removing anything, and a cancelled one reports failure.
	 */
	@Inject(method = "destroyBlock", at = @At("RETURN"))
	private void bulkmine$afterBreak(final BlockPos pos, final CallbackInfoReturnable<Boolean> cir) {
		Before before = bulkmine$before.poll();
		if (before == null || !cir.getReturnValueZ() || level.getBlockState(pos) == before.state()) {
			return;
		}
		BreakHandler.afterBreak(level, player, pos, before.state(), before.blockEntity());
	}
}
