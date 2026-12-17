package io.github.tsiw.bulkmine.test;

import static io.github.tsiw.bulkmine.test.BulkMineGameTests.config;
import static io.github.tsiw.bulkmine.test.BulkMineGameTests.mine;
import static io.github.tsiw.bulkmine.test.BulkMineGameTests.preparePlayer;

import io.github.tsiw.bulkmine.Role;
import io.github.tsiw.bulkmine.VersionCheck;
import io.github.tsiw.bulkmine.command.BulkMineCommand;
import io.github.tsiw.bulkmine.config.BulkMineConfig;
import io.github.tsiw.bulkmine.dial.DialRequests;
import io.github.tsiw.bulkmine.net.BulkMinePayloads.DialRequest;
import io.github.tsiw.bulkmine.registry.BlockWhitelist;
import io.github.tsiw.bulkmine.state.PlayerSettings;
import io.github.tsiw.bulkmine.test.harness.BulkTest;
import io.github.tsiw.bulkmine.test.harness.TestContext;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** The server's half of the dial: what each request changes, and who may make it. */
public class DialGameTests {
	@BulkTest
	public void digBelowSetsCubeAndTreeTogether(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_PICKAXE);

		DialRequests.handle(player, new DialRequest(DialRequest.ACTION_BELOW, 1, ""));
		helper.assertTrue(PlayerSettings.cubeBelow(player) && PlayerSettings.treeBelow(player),
				"dig below did not turn both on");
		DialRequests.handle(player, new DialRequest(DialRequest.ACTION_BELOW, 0, ""));
		helper.assertTrue(!PlayerSettings.cubeBelow(player) && !PlayerSettings.treeBelow(player),
				"dig below did not turn both off");
		helper.succeed();
	}

	@BulkTest
	public void sameKindNarrowsCubeAndLeavesTogether(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_PICKAXE);

		DialRequests.handle(player, new DialRequest(DialRequest.ACTION_SAME_KIND, 1, ""));
		helper.assertTrue(PlayerSettings.cubeSameBlock(player) && !PlayerSettings.treeOtherLeaves(player),
				"same kind on did not narrow both");
		DialRequests.handle(player, new DialRequest(DialRequest.ACTION_SAME_KIND, 0, ""));
		helper.assertTrue(!PlayerSettings.cubeSameBlock(player) && PlayerSettings.treeOtherLeaves(player),
				"same kind off did not widen both");
		DialRequests.handle(player, new DialRequest(DialRequest.ACTION_SAME_KIND, 1, ""));
		helper.succeed();
	}

	@BulkTest
	public void sneakingOnlyHoldsBackUnlessSneaking(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_PICKAXE);
		DialRequests.handle(player, new DialRequest(DialRequest.ACTION_SNEAK_ONLY, 1, ""));
		BlockPos first = new BlockPos(2, 3, 2);
		BlockPos second = new BlockPos(6, 3, 6);
		cube(helper, first);
		cube(helper, second);

		player.setShiftKeyDown(false);
		mine(helper, player, first);
		helper.assertBlockPresent(Blocks.STONE, first.offset(1, 0, 0));

		player.setShiftKeyDown(true);
		mine(helper, player, second);
		helper.assertBlockNotPresent(Blocks.STONE, second.offset(1, 0, 0));

		player.setShiftKeyDown(false);
		PlayerSettings.forget(player);
		helper.assertTrue(!PlayerSettings.sneakOnly(player), "leaving did not forget sneaking only");
		helper.succeed();
	}

	@BulkTest
	public void sneakingMakesNoDifferenceByDefault(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_PICKAXE);
		PlayerSettings.forget(player);
		BlockPos origin = new BlockPos(3, 3, 3);
		cube(helper, origin);

		player.setShiftKeyDown(true);
		mine(helper, player, origin);
		player.setShiftKeyDown(false);

		helper.assertBlockNotPresent(Blocks.STONE, origin.offset(1, 0, 0));
		helper.succeed();
	}

	@BulkTest
	public void playersWithoutPermissionCannotSetBlockTools(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_PICKAXE);
		BulkMineConfig.Blocks blocks = config().blocks;

		DialRequests.handle(player, new DialRequest(DialRequest.ACTION_BLOCK_TOOLS,
				Role.mask(EnumSet.of(Role.AXE)), "minecraft:oak_planks"));

		helper.assertTrue(!blocks.axe.contains("minecraft:oak_planks"), "a mock player without permission listed a block");
		helper.succeed();
	}

	@BulkTest
	public void blockToolsAreSetExactly(final TestContext helper) {
		BulkMineGameTests.resetConfig();
		BulkMineConfig.Blocks blocks = config().blocks;

		BulkMineCommand.setBlockTools(Blocks.OAK_PLANKS, EnumSet.of(Role.AXE, Role.PICKAXE));
		helper.assertTrue(blocks.axe.contains("minecraft:oak_planks") && blocks.pickaxe.contains("minecraft:oak_planks"),
				"the planks were not listed for both");
		BulkMineCommand.setBlockTools(Blocks.OAK_PLANKS, EnumSet.of(Role.SHEARS));
		helper.assertTrue(blocks.shears.contains("minecraft:oak_planks") && !blocks.axe.contains("minecraft:oak_planks")
				&& !blocks.pickaxe.contains("minecraft:oak_planks"), "the old tools stayed");
		helper.assertTrue(BlockWhitelist.rolesFor(Blocks.OAK_PLANKS.defaultBlockState()).equals(EnumSet.of(Role.SHEARS)),
				"the whitelist was not reloaded");

		BulkMineGameTests.restoreConfigFile();
		helper.succeed();
	}

	@BulkTest
	public void choosingNoToolsRemovesOrBlacklists(final TestContext helper) {
		BulkMineGameTests.resetConfig();
		BulkMineConfig.Blocks blocks = config().blocks;

		// Listed only: taking it off the lists is enough.
		boolean denied = BulkMineCommand.setBlockTools(Blocks.STONE, EnumSet.noneOf(Role.class));
		helper.assertTrue(!denied && !blocks.pickaxe.contains("minecraft:stone") && !blocks.blacklist.contains("minecraft:stone"),
				"stone was not simply removed");
		expectNone(helper, Blocks.STONE);

		// A tree's log still works through its tree, so it has to be denied.
		denied = BulkMineCommand.setBlockTools(Blocks.OAK_LOG, EnumSet.noneOf(Role.class));
		helper.assertTrue(denied && blocks.blacklist.contains("minecraft:oak_log"), "the log was not blacklisted");
		expectNone(helper, Blocks.OAK_LOG);

		// Choosing tools again lifts the blacklist.
		BulkMineCommand.setBlockTools(Blocks.OAK_LOG, EnumSet.of(Role.AXE));
		helper.assertTrue(!blocks.blacklist.contains("minecraft:oak_log")
				&& BlockWhitelist.rolesFor(Blocks.OAK_LOG.defaultBlockState()).equals(EnumSet.of(Role.AXE)),
				"choosing the axe did not bring the log back");

		BulkMineGameTests.restoreConfigFile();
		helper.succeed();
	}

	@BulkTest
	public void roleMasksRoundTrip(final TestContext helper) {
		for (int mask = 0; mask < 1 << Role.values().length; mask++) {
			helper.assertTrue(Role.mask(Role.fromMask(mask)) == mask, "mask " + mask + " did not survive");
		}
		helper.succeed();
	}

	@BulkTest
	public void versionsCompareInOrder(final TestContext helper) {
		helper.assertTrue(VersionCheck.encode("1.5.1") == 1_005_001, "1.5.1 encoded as " + VersionCheck.encode("1.5.1"));
		helper.assertTrue(VersionCheck.encode("1.4.10") < VersionCheck.encode("1.5.0"), "1.4.10 not below 1.5.0");
		helper.assertTrue(VersionCheck.encode("1.5.0") < VersionCheck.encode("1.5.1"), "1.5.0 not below 1.5.1");
		helper.assertTrue(VersionCheck.encode("1.10.0") > VersionCheck.encode("1.9.9"), "1.10.0 not above 1.9.9");
		helper.assertTrue(VersionCheck.encode("2.0") == VersionCheck.encode("2.0.0"), "2.0 and 2.0.0 differ");
		helper.assertTrue("1.5.1".equals(VersionCheck.decode(VersionCheck.encode("1.5.1"))), "1.5.1 did not round trip");
		// The server's own version, without the loader part.
		helper.assertTrue(VersionCheck.modVersion().matches("\\d+\\.\\d+\\.\\d+"), "mod version " + VersionCheck.modVersion());
		helper.succeed();
	}

	@BulkTest
	public void updateMessageNamesTheServerVersion(final TestContext helper) {
		String ja = VersionCheck.message("ja_jp", "1.5.1", null);
		helper.assertTrue("このサーバーは BulkMine v1.5.1 を使用しています。アップデートしてください。".equals(ja), ja);
		String en = VersionCheck.message("en_us", "1.5.1", "1.5.0");
		helper.assertTrue("This server uses BulkMine v1.5.1. Please update. (yours: v1.5.0)".equals(en), en);
		helper.succeed();
	}

	@BulkTest
	public void helloChangesNothing(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_PICKAXE);
		boolean below = PlayerSettings.cubeBelow(player);
		DialRequests.handle(player, new DialRequest(DialRequest.ACTION_HELLO, VersionCheck.encode("1.0.0"), ""));
		helper.assertTrue(PlayerSettings.cubeBelow(player) == below, "a hello changed a setting");
		helper.succeed();
	}

	private static void expectNone(final TestContext helper, final Block block) {
		helper.assertTrue(BlockWhitelist.rolesFor(block.defaultBlockState()).isEmpty(),
				block + " still took " + BlockWhitelist.rolesFor(block.defaultBlockState()));
	}

	private static void cube(final TestContext helper, final BlockPos centre) {
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = -1; dy <= 1; dy++) {
				for (int dz = -1; dz <= 1; dz++) {
					helper.setBlock(centre.offset(dx, dy, dz), Blocks.STONE);
				}
			}
		}
	}
}
