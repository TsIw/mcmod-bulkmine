package io.github.tsiw.bulkmine.dial;

import io.github.tsiw.bulkmine.Role;
import io.github.tsiw.bulkmine.command.BulkMineCommand;
import io.github.tsiw.bulkmine.net.BulkMinePayloads.DialRequest;
import io.github.tsiw.bulkmine.net.BulkMinePayloads.DialState;
import io.github.tsiw.bulkmine.platform.Platform;
import io.github.tsiw.bulkmine.registry.BlockWhitelist;
import io.github.tsiw.bulkmine.state.PlayerSettings;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The server's half of the dial: applies what the player chose there and
 * answers with where things now stand. Every request is answered, the plain
 * query included, so the dial always draws what the server actually holds.
 */
public final class DialRequests {
	private DialRequests() {
	}

	/** The order tools are listed in, on the dial and in its messages. */
	public static final Role[] TOOL_ORDER = {Role.PICKAXE, Role.SHOVEL, Role.AXE, Role.HOE, Role.SHEARS};

	public static void handle(final ServerPlayer player, final DialRequest request) {
		if (io.github.tsiw.bulkmine.VersionCheck.onDialRequest(player, request)) {
			return;
		}
		switch (request.action()) {
			case DialRequest.ACTION_BELOW -> {
				boolean below = request.value() != 0;
				PlayerSettings.setCubeBelow(player, below);
				PlayerSettings.setTreeBelow(player, below);
			}
			case DialRequest.ACTION_SAME_KIND -> {
				// One switch for both: the same block in a cube, and a tree's
				// own leaves only. Off takes every kind, other trees' leaves too.
				boolean same = request.value() != 0;
				PlayerSettings.setCubeSameBlock(player, same);
				PlayerSettings.setTreeOtherLeaves(player, !same);
			}
			case DialRequest.ACTION_BLOCK_TOOLS -> setBlockTools(player, request);
			case DialRequest.ACTION_SNEAK_ONLY -> PlayerSettings.setSneakOnly(player, request.value() != 0);
			default -> {
				// A query, or an action from a newer client: just answer.
			}
		}
		reply(player, request.block());
	}

	private static void setBlockTools(final ServerPlayer player, final DialRequest request) {
		Block block = resolve(request.block());
		if (block == null) {
			return;
		}
		// The dial greys this out for anyone else; a request anyway is ignored.
		// No message either way: the dial's reply shows what changed.
		if (canManage(player)) {
			BulkMineCommand.setBlockTools(block, Role.fromMask(request.value()));
		}
	}

	/** Tells the client its settings and, when it named one, where that block stands. */
	public static void reply(final ServerPlayer player, final String blockId) {
		if (player.connection == null || !Platform.get().canSendDial(player)) {
			return;
		}

		int flags = 0;
		if (PlayerSettings.cubeBelow(player)) {
			flags |= DialState.FLAG_CUBE_BELOW;
		}
		if (PlayerSettings.treeBelow(player)) {
			flags |= DialState.FLAG_TREE_BELOW;
		}
		if (PlayerSettings.cubeSameBlock(player)) {
			flags |= DialState.FLAG_CUBE_SAME_BLOCK;
		}
		if (PlayerSettings.treeOtherLeaves(player)) {
			flags |= DialState.FLAG_TREE_OTHER_LEAVES;
		}
		if (canManage(player)) {
			flags |= DialState.FLAG_CAN_MANAGE;
		}

		Block block = resolve(blockId);
		if (block == null) {
			Platform.get().sendDial(player, new DialState(flags, "", 0, 0, 0));
			return;
		}
		BlockState state = block.defaultBlockState();
		Platform.get().sendDial(player, new DialState(flags, blockId,
				Role.mask(BlockWhitelist.listedRoles(state)),
				Role.mask(BlockWhitelist.rolesFor(state)),
				Role.mask(BlockWhitelist.appropriateRoles(state))));
	}

	private static boolean canManage(final ServerPlayer player) {
		return BulkMineCommand.canManage(player.createCommandSourceStack());
	}

	/** The block for this id, or null for an empty, malformed or unknown one, or air. */
	private static Block resolve(final String id) {
		if (id == null || id.isEmpty()) {
			return null;
		}
		Identifier parsed = Identifier.tryParse(id);
		if (parsed == null) {
			return null;
		}
		Block block = BuiltInRegistries.BLOCK.getOptional(parsed).orElse(null);
		if (block == null || block.defaultBlockState().isAir()) {
			return null;
		}
		return block;
	}
}
