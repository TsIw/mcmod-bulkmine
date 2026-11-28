package io.github.tsiw.bulkmine.test.harness;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * What one test sees: its own patch of the world, addressed relative to a
 * corner, and assertions that fail it. Shaped like the game's own test
 * helper, which the tests were first written against, so they read the same.
 */
public final class TestContext {
	private final GameTestHelper host;
	private final BlockPos origin;

	TestContext(final GameTestHelper host, final BlockPos origin) {
		this.host = host;
		this.origin = origin;
	}

	public ServerLevel getLevel() {
		return host.getLevel();
	}

	public BlockPos absolutePos(final BlockPos relative) {
		return origin.offset(relative.getX(), relative.getY(), relative.getZ());
	}

	public void setBlock(final BlockPos relative, final Block block) {
		setBlock(relative, block.defaultBlockState());
	}

	public void setBlock(final BlockPos relative, final BlockState state) {
		getLevel().setBlock(absolutePos(relative), state, Block.UPDATE_ALL);
	}

	public BlockState getBlockState(final BlockPos relative) {
		return getLevel().getBlockState(absolutePos(relative));
	}

	public void assertBlockPresent(final Block block, final BlockPos relative) {
		BlockState state = getBlockState(relative);
		if (!state.is(block)) {
			throw new TestFailure("expected " + name(block) + " at " + relative.toShortString()
					+ ", found " + name(state.getBlock()));
		}
	}

	public void assertBlockNotPresent(final Block block, final BlockPos relative) {
		if (getBlockState(relative).is(block)) {
			throw new TestFailure("did not expect " + name(block) + " at " + relative.toShortString());
		}
	}

	public void assertItemEntityPresent(final Item item, final BlockPos relative, final double radius) {
		if (itemsNear(item, relative, radius).isEmpty()) {
			throw new TestFailure("expected a dropped " + item + " within " + radius + " of " + relative.toShortString());
		}
	}

	public void assertItemEntityNotPresent(final Item item, final BlockPos relative, final double radius) {
		if (!itemsNear(item, relative, radius).isEmpty()) {
			throw new TestFailure("did not expect a dropped " + item + " within " + radius + " of " + relative.toShortString());
		}
	}

	/** Dropped items of this kind within {@code radius} of the middle of a block. */
	private List<ItemEntity> itemsNear(final Item item, final BlockPos relative, final double radius) {
		BlockPos centre = absolutePos(relative);
		AABB box = new AABB(centre.getX() + 0.5 - radius, centre.getY() + 0.5 - radius, centre.getZ() + 0.5 - radius,
				centre.getX() + 0.5 + radius, centre.getY() + 0.5 + radius, centre.getZ() + 0.5 + radius);
		return getLevel().getEntitiesOfClass(ItemEntity.class, box, entity -> entity.getItem().is(item));
	}

	public void assertTrue(final boolean condition, final String message) {
		if (!condition) {
			throw new TestFailure(message);
		}
	}

	public void assertFalse(final boolean condition, final String message) {
		assertTrue(!condition, message);
	}

	public void fail(final String message) {
		throw new TestFailure(message);
	}

	/** Kept so the tests read as they did; returning is what passes a test. */
	public void succeed() {
	}

	@SuppressWarnings("removal")
	public ServerPlayer makeMockServerPlayerInLevel() {
		//? if forge && <1.20.2 {
		/*// The game's own mock joins with a connection that has no network
		// channel, and Forge 1.20.1 sends its registry packets down that
		// channel as anyone joins. The same mock, with an in-memory channel.
		ServerLevel level = host.getLevel();
		ServerPlayer player = new ServerPlayer(level.getServer(), level,
				new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "test-mock-player")) {
			@Override
			public boolean isSpectator() {
				return false;
			}

			@Override
			public boolean isCreative() {
				return true;
			}
		};
		net.minecraft.network.Connection connection =
				new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
		new io.netty.channel.embedded.EmbeddedChannel(connection);
		level.getServer().getPlayerList().placeNewPlayer(connection, player);
		return player;
		*///?} else
		return host.makeMockServerPlayerInLevel();
	}

	private static String name(final Block block) {
		return block.getName().getString();
	}

	/** A failed assertion, as opposed to the test blowing up. */
	public static final class TestFailure extends RuntimeException {
		public TestFailure(final String message) {
			super(message);
		}
	}
}
