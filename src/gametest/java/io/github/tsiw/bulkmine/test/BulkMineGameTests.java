package io.github.tsiw.bulkmine.test;

import io.github.tsiw.bulkmine.Role;
import io.github.tsiw.bulkmine.config.BulkMineConfig;
import io.github.tsiw.bulkmine.config.ConfigManager;
import io.github.tsiw.bulkmine.config.ConfigWriter;
import io.github.tsiw.bulkmine.mining.BreakExecutor;
import io.github.tsiw.bulkmine.mining.CubeMiner;
import io.github.tsiw.bulkmine.registry.BlockWhitelist;
import io.github.tsiw.bulkmine.registry.ToolRegistry;
import io.github.tsiw.bulkmine.state.PlayerSettings;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import io.github.tsiw.bulkmine.test.harness.BulkTest;
import io.github.tsiw.bulkmine.test.harness.TestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Covers the server-side rules end to end: shape, whitelist, roles, felling,
 * durability and drop placement.
 *
 * <p>Breaks go through {@code ServerPlayerGameMode.destroyBlock}, the real
 * path, rather than firing the Fabric events by hand. That matters for tool
 * wear: vanilla spends its own durability point at a specific moment relative
 * to the break events, and only the real path gets that ordering right.
 */
public class BulkMineGameTests {
	// ------------------------------------------------------------ cube shape

	@BulkTest
	public void cubeLeavesTheLayerBelowIntact(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_PICKAXE);
		BlockPos origin = new BlockPos(3, 3, 3);
		fill(helper, origin, 1, Blocks.STONE);

		mine(helper, player, origin);

		// The 3x3 slice under the cursor is untouched...
		forEachOffset(1, (dx, dz) -> helper.assertBlockPresent(Blocks.STONE, origin.offset(dx, -1, dz)));
		// ...while the cursor's own layer and the one above it are gone.
		forEachOffset(1, (dx, dz) -> {
			helper.assertBlockNotPresent(Blocks.STONE, origin.offset(dx, 0, dz));
			helper.assertBlockNotPresent(Blocks.STONE, origin.offset(dx, 1, dz));
		});
		helper.succeed();
	}

	@BulkTest
	public void cubeBelowTakesTheWholeCube(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_PICKAXE);
		PlayerSettings.setCubeBelow(player, true);
		BlockPos origin = new BlockPos(3, 3, 3);
		fill(helper, origin, 1, Blocks.STONE);
		helper.setBlock(origin.offset(0, -2, 0), Blocks.STONE);

		mine(helper, player, origin);

		// All three layers go, the one under the cursor included...
		for (int dy = -1; dy <= 1; dy++) {
			int y = dy;
			forEachOffset(1, (dx, dz) -> helper.assertBlockNotPresent(Blocks.STONE, origin.offset(dx, y, dz)));
		}
		// ...and nothing past the cube.
		helper.assertBlockPresent(Blocks.STONE, origin.offset(0, -2, 0));
		helper.succeed();
	}

	@BulkTest
	public void cubeBelowAtSizeFiveTakesFiveLayers(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_PICKAXE);
		PlayerSettings.setCubeSize(player, 5);
		PlayerSettings.setCubeBelow(player, true);
		BlockPos origin = new BlockPos(4, 4, 4);
		fill(helper, origin, 2, Blocks.STONE);
		helper.setBlock(origin.offset(0, -3, 0), Blocks.STONE);

		mine(helper, player, origin);

		for (int dy = -2; dy <= 2; dy++) {
			int y = dy;
			forEachOffset(2, (dx, dz) -> helper.assertBlockNotPresent(Blocks.STONE, origin.offset(dx, y, dz)));
		}
		helper.assertBlockPresent(Blocks.STONE, origin.offset(0, -3, 0));
		helper.succeed();
	}

	@BulkTest
	public void cubeBelowStillLeavesLogs(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.NETHERITE_PICKAXE);
		registerTool(Items.NETHERITE_PICKAXE, Role.ALL);
		PlayerSettings.setCubeBelow(player, true);
		BlockPos origin = new BlockPos(3, 3, 3);
		fill(helper, origin, 1, Blocks.STONE);

		BlockPos log = origin.offset(1, -1, 1);
		helper.setBlock(log, Blocks.OAK_LOG);

		mine(helper, player, origin);

		helper.assertBlockNotPresent(Blocks.STONE, origin.offset(-1, -1, -1));
		helper.assertBlockPresent(Blocks.OAK_LOG, log);
		helper.succeed();
	}

	@BulkTest
	public void cubeBelowStillSkipsWhatTheToolCannotHarvest(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.WOODEN_PICKAXE);
		PlayerSettings.setCubeBelow(player, true);
		BlockPos origin = new BlockPos(3, 3, 3);
		fill(helper, origin, 1, Blocks.STONE);

		BlockPos ore = origin.offset(0, -1, 0);
		helper.setBlock(ore, Blocks.IRON_ORE);

		mine(helper, player, origin);

		helper.assertBlockNotPresent(Blocks.STONE, origin.offset(1, -1, 0));
		helper.assertBlockPresent(Blocks.IRON_ORE, ore);
		helper.succeed();
	}

	@BulkTest
	public void commandsTurnTheBelowSettingsOnAndOff(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_PICKAXE);
		net.minecraft.commands.Commands commands = helper.getLevel().getServer().getCommands();

		commands.performPrefixedCommand(player.createCommandSourceStack(), "bulkmine config cubeBelow on");
		helper.assertTrue(PlayerSettings.cubeBelow(player), "cubeBelow on did not take");
		helper.assertTrue(!PlayerSettings.treeBelow(player), "cubeBelow on also changed treeBelow");

		commands.performPrefixedCommand(player.createCommandSourceStack(), "bulkmine config treeBelow on");
		helper.assertTrue(PlayerSettings.treeBelow(player), "treeBelow on did not take");

		commands.performPrefixedCommand(player.createCommandSourceStack(), "bulkmine config cubeBelow off");
		helper.assertTrue(!PlayerSettings.cubeBelow(player), "cubeBelow off did not take");
		helper.assertTrue(PlayerSettings.treeBelow(player), "cubeBelow off also changed treeBelow");

		commands.performPrefixedCommand(player.createCommandSourceStack(), "bulkmine config treeBelow off");
		helper.assertTrue(!PlayerSettings.treeBelow(player), "treeBelow off did not take");
		helper.succeed();
	}

	@BulkTest
	public void treeBelowLeavesTheCubeAsItWas(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_PICKAXE);
		PlayerSettings.setTreeBelow(player, true);
		BlockPos origin = new BlockPos(3, 3, 3);
		fill(helper, origin, 1, Blocks.STONE);

		mine(helper, player, origin);

		forEachOffset(1, (dx, dz) -> helper.assertBlockPresent(Blocks.STONE, origin.offset(dx, -1, dz)));
		helper.succeed();
	}

	@BulkTest
	public void cubeSameBlockKeepsToTheBlockThatWasHit(final TestContext helper) {
		// A paxel, so the cube would otherwise take the dirt as well.
		ServerPlayer player = preparePlayer(helper, Items.NETHERITE_PICKAXE);
		registerTool(Items.NETHERITE_PICKAXE, Role.ALL);
		PlayerSettings.setCubeSameBlock(player, true);
		BlockPos origin = new BlockPos(3, 3, 3);
		fill(helper, origin, 1, Blocks.STONE);

		BlockPos deepslate = origin.offset(1, 0, 0);
		BlockPos andesite = origin.offset(0, 1, 0);
		BlockPos dirt = origin.offset(-1, 0, 1);
		BlockPos ore = origin.offset(1, 1, 1);
		helper.setBlock(deepslate, Blocks.DEEPSLATE);
		helper.setBlock(andesite, Blocks.ANDESITE);
		helper.setBlock(dirt, Blocks.DIRT);
		helper.setBlock(ore, Blocks.IRON_ORE);

		mine(helper, player, origin);

		helper.assertBlockNotPresent(Blocks.STONE, origin.offset(-1, 0, -1));
		helper.assertBlockNotPresent(Blocks.STONE, origin.offset(1, 1, -1));
		helper.assertBlockPresent(Blocks.DEEPSLATE, deepslate);
		helper.assertBlockPresent(Blocks.ANDESITE, andesite);
		helper.assertBlockPresent(Blocks.DIRT, dirt);
		helper.assertBlockPresent(Blocks.IRON_ORE, ore);
		helper.succeed();
	}

	@BulkTest
	public void cubeTakesEveryKindUnlessToldOtherwise(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_PICKAXE);
		BlockPos origin = new BlockPos(3, 3, 3);
		fill(helper, origin, 1, Blocks.STONE);

		BlockPos deepslate = origin.offset(1, 0, 0);
		BlockPos ore = origin.offset(1, 1, 1);
		helper.setBlock(deepslate, Blocks.DEEPSLATE);
		helper.setBlock(ore, Blocks.IRON_ORE);

		mine(helper, player, origin);

		helper.assertBlockNotPresent(Blocks.DEEPSLATE, deepslate);
		helper.assertBlockNotPresent(Blocks.IRON_ORE, ore);
		helper.succeed();
	}

	@BulkTest
	public void commandsTurnTheKindSettingsOnAndOff(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_PICKAXE);
		net.minecraft.commands.Commands commands = helper.getLevel().getServer().getCommands();

		commands.performPrefixedCommand(player.createCommandSourceStack(), "bulkmine config cubeSameBlock on");
		helper.assertTrue(PlayerSettings.cubeSameBlock(player), "cubeSameBlock on did not take");
		helper.assertTrue(!PlayerSettings.treeOtherLeaves(player), "cubeSameBlock on also changed treeOtherLeaves");

		commands.performPrefixedCommand(player.createCommandSourceStack(), "bulkmine config treeOtherLeaves on");
		helper.assertTrue(PlayerSettings.treeOtherLeaves(player), "treeOtherLeaves on did not take");

		commands.performPrefixedCommand(player.createCommandSourceStack(), "bulkmine config cubeSameBlock off");
		helper.assertTrue(!PlayerSettings.cubeSameBlock(player), "cubeSameBlock off did not take");
		helper.assertTrue(PlayerSettings.treeOtherLeaves(player), "cubeSameBlock off also changed treeOtherLeaves");

		commands.performPrefixedCommand(player.createCommandSourceStack(), "bulkmine config treeOtherLeaves off");
		helper.assertTrue(!PlayerSettings.treeOtherLeaves(player), "treeOtherLeaves off did not take");
		helper.assertTrue(!PlayerSettings.cubeBelow(player) && !PlayerSettings.treeBelow(player),
				"the kind settings changed a below setting");
		helper.succeed();
	}

	@BulkTest
	public void cubeShapeIsEighteenPositions(final TestContext helper) {
		List<BlockPos> positions = CubeMiner.collect(BlockPos.ZERO, 3, false);
		// 3x3x2 minus the origin, which vanilla already broke.
		helper.assertTrue(positions.size() == 17, "expected 17 extra positions, got " + positions.size());
		helper.assertTrue(positions.stream().noneMatch(pos -> pos.getY() < 0), "cube reached below the cursor");
		helper.assertTrue(CubeMiner.collect(BlockPos.ZERO, 5, false).size() == 74, "5x5x3 should be 74 extra positions");
		// With the layers below: the whole cube, still minus the origin.
		helper.assertTrue(CubeMiner.collect(BlockPos.ZERO, 3, true).size() == 26, "3x3x3 should be 26 extra positions");
		helper.assertTrue(CubeMiner.collect(BlockPos.ZERO, 5, true).size() == 124, "5x5x5 should be 124 extra positions");
		helper.succeed();
	}

	@BulkTest
	public void cubeSkipsBlocksOffTheWhitelist(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_PICKAXE);
		BlockPos origin = new BlockPos(3, 3, 3);
		fill(helper, origin, 1, Blocks.STONE);

		BlockPos crafted = origin.offset(1, 0, 1);
		helper.setBlock(crafted, Blocks.OAK_PLANKS);

		mine(helper, player, origin);

		helper.assertBlockPresent(Blocks.OAK_PLANKS, crafted);
		helper.succeed();
	}

	@BulkTest
	public void pickaxeDoesNotDigDirt(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_PICKAXE);
		BlockPos origin = new BlockPos(3, 3, 3);
		fill(helper, origin, 1, Blocks.STONE);

		BlockPos dirt = origin.offset(1, 0, 0);
		helper.setBlock(dirt, Blocks.DIRT);

		mine(helper, player, origin);

		helper.assertBlockPresent(Blocks.DIRT, dirt);
		helper.succeed();
	}

	@BulkTest
	public void multiRoleToolCrossesCategories(final TestContext helper) {
		// Stand in for a paxel: one item registered as pickaxe, axe and shovel.
		// It has to be a pickaxe rather than, say, a hoe, because a real paxel
		// declares itself correct for all four mineable tags and blocks the
		// tool cannot harvest are now skipped.
		ServerPlayer player = preparePlayer(helper, Items.NETHERITE_PICKAXE);
		registerTool(Items.NETHERITE_PICKAXE, Role.ALL);
		BlockPos origin = new BlockPos(3, 3, 3);
		fill(helper, origin, 1, Blocks.STONE);

		BlockPos dirt = origin.offset(1, 0, 0);
		helper.setBlock(dirt, Blocks.DIRT);

		mine(helper, player, origin);

		helper.assertBlockNotPresent(Blocks.DIRT, dirt);
		helper.assertBlockNotPresent(Blocks.STONE, origin.offset(-1, 0, 0));
		helper.succeed();
	}

	@BulkTest
	public void cubeNeverEatsLogs(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.NETHERITE_PICKAXE);
		registerTool(Items.NETHERITE_PICKAXE, Role.ALL);
		BlockPos origin = new BlockPos(3, 3, 3);
		fill(helper, origin, 1, Blocks.STONE);

		BlockPos log = origin.offset(1, 1, 1);
		helper.setBlock(log, Blocks.OAK_LOG);

		mine(helper, player, origin);

		// Logs belong to felling, so digging beside a tree leaves the trunk.
		helper.assertBlockPresent(Blocks.OAK_LOG, log);
		helper.succeed();
	}

	// --------------------------------------------------------------- felling

	@BulkTest
	public void fellingGoesUpwardsOnly(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_AXE);
		config().breakLeaves = false;

		BlockPos below = new BlockPos(3, 1, 3);
		BlockPos origin = new BlockPos(3, 2, 3);
		helper.setBlock(below, Blocks.OAK_LOG);
		for (int y = 2; y <= 6; y++) {
			helper.setBlock(new BlockPos(3, y, 3), Blocks.OAK_LOG);
		}

		mine(helper, player, origin);

		helper.assertBlockPresent(Blocks.OAK_LOG, below);
		for (int y = 3; y <= 6; y++) {
			helper.assertBlockNotPresent(Blocks.OAK_LOG, new BlockPos(3, y, 3));
		}
		helper.succeed();
	}

	@BulkTest
	public void fellingFollowsDiagonals(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_AXE);
		config().breakLeaves = false;

		BlockPos origin = new BlockPos(2, 2, 2);
		BlockPos diagonal = new BlockPos(3, 3, 3);
		helper.setBlock(origin, Blocks.OAK_LOG);
		helper.setBlock(diagonal, Blocks.OAK_LOG);

		mine(helper, player, origin);

		helper.assertBlockNotPresent(Blocks.OAK_LOG, diagonal);
		helper.succeed();
	}

	@BulkTest
	public void fellingIgnoresOtherSpecies(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_AXE);
		config().breakLeaves = false;

		BlockPos origin = new BlockPos(3, 2, 3);
		BlockPos birch = new BlockPos(3, 3, 3);
		helper.setBlock(origin, Blocks.OAK_LOG);
		helper.setBlock(birch, Blocks.BIRCH_LOG);

		mine(helper, player, origin);

		helper.assertBlockPresent(Blocks.BIRCH_LOG, birch);
		helper.succeed();
	}

	@BulkTest
	public void fellingClearsNearbyLeaves(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_AXE);
		config().breakLeaves = true;
		config().leafDistance = 2;

		BlockPos origin = new BlockPos(3, 2, 3);
		helper.setBlock(origin, Blocks.OAK_LOG);

		BlockPos near = new BlockPos(4, 2, 3);
		BlockPos alsoNear = new BlockPos(5, 2, 3);
		BlockPos tooFar = new BlockPos(6, 2, 3);
		helper.setBlock(near, Blocks.OAK_LEAVES);
		helper.setBlock(alsoNear, Blocks.OAK_LEAVES);
		helper.setBlock(tooFar, Blocks.OAK_LEAVES);

		mine(helper, player, origin);

		helper.assertBlockNotPresent(Blocks.OAK_LEAVES, near);
		helper.assertBlockNotPresent(Blocks.OAK_LEAVES, alsoNear);
		helper.assertBlockPresent(Blocks.OAK_LEAVES, tooFar);
		helper.succeed();
	}

	@BulkTest
	public void fellingRespectsTheLogCap(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_AXE);
		config().breakLeaves = false;
		config().maxLogs = 2;

		BlockPos origin = new BlockPos(3, 1, 3);
		for (int y = 1; y <= 6; y++) {
			helper.setBlock(new BlockPos(3, y, 3), Blocks.OAK_LOG);
		}

		mine(helper, player, origin);

		long left = 0;
		for (int y = 2; y <= 6; y++) {
			if (helper.getBlockState(new BlockPos(3, y, 3)).is(Blocks.OAK_LOG)) {
				left++;
			}
		}
		helper.assertTrue(left == 3, "cap of 2 should have left 3 of the 5 logs above, left " + left);
		helper.succeed();
	}

	// ------------------------------------------------------- drops, tool wear

	@BulkTest
	public void dropsLandOnTheOriginWhenAggregated(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_PICKAXE);
		config().aggregateDrops = true;

		BlockPos origin = new BlockPos(3, 3, 3);
		fill(helper, origin, 1, Blocks.COBBLESTONE);

		mine(helper, player, origin);

		helper.assertItemEntityPresent(Items.COBBLESTONE, origin, 1.0);
		helper.assertItemEntityNotPresent(Items.COBBLESTONE, origin.offset(1, 1, 1), 0.4);
		helper.succeed();
	}

	@BulkTest
	public void toolWithTwoDurabilitySurvivesOnOne(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_PICKAXE);
		ItemStack tool = player.getMainHandItem();
		// Two points left, far fewer than the 17 blocks about to be broken.
		tool.setDamageValue(tool.getMaxDamage() - 2);

		BlockPos origin = new BlockPos(3, 3, 3);
		fill(helper, origin, 1, Blocks.STONE);

		mine(helper, player, origin);

		ItemStack after = player.getMainHandItem();
		helper.assertFalse(after.isEmpty(), "the tool should not have broken");
		int remaining = after.getMaxDamage() - after.getDamageValue();
		helper.assertTrue(remaining == 1, "expected 1 durability left, got " + remaining);

		// And the sweep still completed despite running out of durability.
		helper.assertBlockNotPresent(Blocks.STONE, origin.offset(1, 1, 1));
		helper.succeed();
	}

	@BulkTest
	public void onlyAToolThatWillSurviveIsWarnedAboutTheLimit(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_PICKAXE);
		ItemStack tool = player.getMainHandItem();

		// Two points left: the sweep stops early and the tool lives on one,
		// which is exactly what the warning is for.
		tool.setDamageValue(tool.getMaxDamage() - 2);
		helper.assertTrue(BreakExecutor.toolSurvivesTheSwing(player, tool.copy()),
				"a tool that survives the swing should be warned");

		// One point left: the game spends it on the cursor block and the tool is
		// gone, so warning about a limit would be talking about nothing.
		tool.setDamageValue(tool.getMaxDamage() - 1);
		helper.assertFalse(BreakExecutor.toolSurvivesTheSwing(player, tool.copy()),
				"a tool about to break should not be warned");
		helper.succeed();
	}

	@BulkTest
	public void aBadWarningSoundIdDoesNotStopTheSweep(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_PICKAXE);
		// A typo in a hand-edited config should cost the player a noise and
		// nothing else -- this runs on the swing that hits the durability floor.
		config().durabilityWarningSound = "minecraft:no.such.sound";
		ItemStack tool = player.getMainHandItem();
		tool.setDamageValue(tool.getMaxDamage() - 2);

		BlockPos origin = new BlockPos(3, 3, 3);
		fill(helper, origin, 1, Blocks.STONE);

		mine(helper, player, origin);

		helper.assertFalse(player.getMainHandItem().isEmpty(), "the tool should not have broken");
		helper.assertBlockNotPresent(Blocks.STONE, origin.offset(1, 1, 1));
		helper.succeed();
	}

	@BulkTest
	public void toolWithOneDurabilityBreaksButSweepFinishes(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_PICKAXE);
		ItemStack tool = player.getMainHandItem();
		// Its very last point: vanilla spends it on the origin block.
		tool.setDamageValue(tool.getMaxDamage() - 1);

		BlockPos origin = new BlockPos(3, 3, 3);
		fill(helper, origin, 1, Blocks.STONE);

		mine(helper, player, origin);

		helper.assertTrue(player.getMainHandItem().isEmpty(), "the tool should have broken");
		// Breaking the tool must not cut the sweep short.
		forEachOffset(1, (dx, dz) -> {
			helper.assertBlockNotPresent(Blocks.STONE, origin.offset(dx, 0, dz));
			helper.assertBlockNotPresent(Blocks.STONE, origin.offset(dx, 1, dz));
		});
		helper.succeed();
	}

	@BulkTest
	public void fullDurabilityChanceChargesForEveryBlock(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_PICKAXE);

		BlockPos origin = new BlockPos(3, 3, 3);
		fill(helper, origin, 1, Blocks.STONE);

		mine(helper, player, origin);

		// The seventeen blocks of the sweep plus the one the game broke itself.
		int damage = player.getMainHandItem().getDamageValue();
		helper.assertTrue(damage == 18, "expected 18 durability spent, got " + damage);
		helper.succeed();
	}

	@BulkTest
	public void zeroDurabilityChanceCostsOnlyTheCursorBlock(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_PICKAXE);
		config().durabilityChance = 0.0;
		player.getMainHandItem().setDamageValue(100);

		BlockPos origin = new BlockPos(3, 3, 3);
		fill(helper, origin, 1, Blocks.STONE);

		mine(helper, player, origin);

		// Seventeen free blocks, and the one point the game itself spends on the
		// block under the cursor, which is none of our business.
		int damage = player.getMainHandItem().getDamageValue();
		helper.assertTrue(damage == 101, "expected only the cursor block charged, damage is " + damage);
		// Free or not, the sweep still ran.
		helper.assertBlockNotPresent(Blocks.STONE, origin.offset(1, 1, 1));
		helper.succeed();
	}

	@BulkTest
	public void zeroDurabilityChanceStillLetsTheCursorBlockBreakTheTool(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_PICKAXE);
		config().durabilityChance = 0.0;
		ItemStack tool = player.getMainHandItem();
		tool.setDamageValue(tool.getMaxDamage() - 1);

		BlockPos origin = new BlockPos(3, 3, 3);
		fill(helper, origin, 1, Blocks.STONE);

		mine(helper, player, origin);

		// Charging nothing for the sweep does not spare a tool on its last point:
		// the game spends that point on the cursor block regardless.
		helper.assertTrue(player.getMainHandItem().isEmpty(), "the tool should have broken");
		helper.succeed();
	}

	@BulkTest
	public void theToggleKeyStepsThroughTheSizesThenOff(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_PICKAXE);
		// preparePlayer leaves it on at the server's starting size.
		helper.assertTrue(PlayerSettings.cubeSize(player) == 3, "expected to start on 3");

		PlayerSettings.cycle(player);
		helper.assertTrue(PlayerSettings.isEnabled(player) && PlayerSettings.cubeSize(player) == 5,
				"expected on at 5, got " + state(player));

		PlayerSettings.cycle(player);
		helper.assertFalse(PlayerSettings.isEnabled(player), "expected off after the last size");

		PlayerSettings.cycle(player);
		helper.assertTrue(PlayerSettings.isEnabled(player) && PlayerSettings.cubeSize(player) == 3,
				"expected back to the first size, got " + state(player));
		helper.succeed();
	}

	@BulkTest
	public void theToggleKeyTurnsOffFromASizeItDoesNotKnow(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_PICKAXE);
		// Set by hand, and not one of the cycle's steps.
		PlayerSettings.setCubeSize(player, 9);

		PlayerSettings.cycle(player);
		helper.assertFalse(PlayerSettings.isEnabled(player), "expected off, got " + state(player));

		// The next press starts the cycle over rather than resuming from the 9.
		PlayerSettings.cycle(player);
		helper.assertTrue(PlayerSettings.cubeSize(player) == 3, "expected 3, got " + state(player));
		helper.succeed();
	}

	@BulkTest
	public void cubeSizeIsPerPlayer(final TestContext helper) {
		ServerPlayer small = preparePlayer(helper, Items.DIAMOND_PICKAXE);
		PlayerSettings.setCubeSize(small, 1);
		BlockPos smallOrigin = new BlockPos(2, 2, 2);
		fill(helper, smallOrigin, 1, Blocks.STONE);
		mine(helper, small, smallOrigin);
		// Size 1 is the origin alone, so its neighbour survives.
		helper.assertBlockPresent(Blocks.STONE, smallOrigin.offset(1, 0, 0));

		ServerPlayer big = helper.makeMockServerPlayerInLevel();
		big.getAbilities().instabuild = false;
		big.onUpdateAbilities();
		big.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
		PlayerSettings.setEnabled(big, true);
		PlayerSettings.setCubeSize(big, 3);

		BlockPos bigOrigin = new BlockPos(5, 5, 5);
		fill(helper, bigOrigin, 1, Blocks.STONE);
		mine(helper, big, bigOrigin);
		helper.assertBlockNotPresent(Blocks.STONE, bigOrigin.offset(1, 0, 0));

		// The first player's size was untouched by the second player's change.
		helper.assertTrue(PlayerSettings.cubeSize(small) == 1,
				"expected size 1, got " + PlayerSettings.cubeSize(small));
		helper.succeed();
	}

	@BulkTest
	public void belowSettingsStartOffAndArePerPlayer(final TestContext helper) {
		ServerPlayer first = preparePlayer(helper, Items.DIAMOND_PICKAXE);
		ServerPlayer second = helper.makeMockServerPlayerInLevel();
		helper.assertTrue(!PlayerSettings.cubeBelow(first) && !PlayerSettings.treeBelow(first),
				"both should start off");

		PlayerSettings.setCubeBelow(first, true);
		PlayerSettings.setTreeBelow(first, true);

		helper.assertTrue(PlayerSettings.cubeBelow(first) && PlayerSettings.treeBelow(first), "first turned both on");
		helper.assertTrue(!PlayerSettings.cubeBelow(second) && !PlayerSettings.treeBelow(second),
				"second should be untouched");
		helper.succeed();
	}

	@BulkTest
	public void blacklistBeatsTheWhitelist(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_PICKAXE);
		config().blocks.blacklist.add("minecraft:diamond_ore");
		BlockWhitelist.reload(ConfigManager.get());

		BlockPos origin = new BlockPos(3, 3, 3);
		fill(helper, origin, 1, Blocks.STONE);
		BlockPos ore = origin.offset(1, 0, 0);
		helper.setBlock(ore, Blocks.DIAMOND_ORE);

		mine(helper, player, origin);

		// diamond_ore is on the pickaxe list, but the blacklist wins.
		helper.assertBlockPresent(Blocks.DIAMOND_ORE, ore);
		helper.assertBlockNotPresent(Blocks.STONE, origin.offset(-1, 0, 0));
		helper.succeed();
	}

	@BulkTest
	public void removingABlockFromTheConfigStopsItBeingMined(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_PICKAXE);
		// Nothing is hard-coded: dropping the line is enough to exclude it.
		config().blocks.pickaxe.remove("minecraft:andesite");
		BlockWhitelist.reload(ConfigManager.get());

		BlockPos origin = new BlockPos(3, 3, 3);
		fill(helper, origin, 1, Blocks.STONE);
		BlockPos andesite = origin.offset(1, 0, 0);
		helper.setBlock(andesite, Blocks.ANDESITE);

		mine(helper, player, origin);

		helper.assertBlockPresent(Blocks.ANDESITE, andesite);
		helper.succeed();
	}

	// --------------------------------------------------- tool strong enough

	@BulkTest
	public void tooWeakAToolSkipsTheBlocksItCannotHarvest(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.STONE_PICKAXE);

		BlockPos origin = new BlockPos(3, 3, 3);
		fill(helper, origin, 1, Blocks.STONE);
		BlockPos ore = origin.offset(1, 0, 0);
		helper.setBlock(ore, Blocks.DIAMOND_ORE);

		mine(helper, player, origin);

		// Stone drops for a stone pickaxe; diamond ore would drop nothing, so
		// destroying it in bulk would just waste it.
		helper.assertBlockPresent(Blocks.DIAMOND_ORE, ore);
		helper.assertBlockNotPresent(Blocks.STONE, origin.offset(-1, 0, 0));
		helper.succeed();
	}

	@BulkTest
	public void tooWeakAToolOnTheCursorBlockSweepsNothing(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.STONE_PICKAXE);

		BlockPos origin = new BlockPos(3, 3, 3);
		fill(helper, origin, 1, Blocks.DIAMOND_ORE);

		mine(helper, player, origin);

		// The game still breaks what the player aimed at...
		helper.assertBlockNotPresent(Blocks.DIAMOND_ORE, origin);
		// ...but nothing else goes with it.
		helper.assertBlockPresent(Blocks.DIAMOND_ORE, origin.offset(1, 0, 0));
		helper.assertBlockPresent(Blocks.DIAMOND_ORE, origin.offset(0, 1, 0));
		helper.succeed();
	}

	@BulkTest
	public void requireCorrectToolCanBeTurnedOff(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.STONE_PICKAXE);
		config().requireCorrectTool = false;

		BlockPos origin = new BlockPos(3, 3, 3);
		fill(helper, origin, 1, Blocks.STONE);
		BlockPos ore = origin.offset(1, 0, 0);
		helper.setBlock(ore, Blocks.DIAMOND_ORE);

		mine(helper, player, origin);

		helper.assertBlockNotPresent(Blocks.DIAMOND_ORE, ore);
		helper.succeed();
	}

	@BulkTest
	public void aStrongEnoughToolStillClearsTheOre(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.IRON_PICKAXE);

		BlockPos origin = new BlockPos(3, 3, 3);
		fill(helper, origin, 1, Blocks.STONE);
		BlockPos ore = origin.offset(1, 0, 0);
		helper.setBlock(ore, Blocks.DIAMOND_ORE);

		mine(helper, player, origin);

		helper.assertBlockNotPresent(Blocks.DIAMOND_ORE, ore);
		helper.succeed();
	}

	// ------------------------------------------------------------- gating

	@BulkTest
	public void nothingHappensWhenToggledOff(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_PICKAXE);
		PlayerSettings.setEnabled(player, false);

		BlockPos origin = new BlockPos(3, 3, 3);
		fill(helper, origin, 1, Blocks.STONE);

		mine(helper, player, origin);

		helper.assertBlockPresent(Blocks.STONE, origin.offset(1, 0, 0));
		helper.succeed();
	}

	@BulkTest
	public void unregisteredToolDoesNothing(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.STICK);
		BlockPos origin = new BlockPos(3, 3, 3);
		fill(helper, origin, 1, Blocks.STONE);

		mine(helper, player, origin);

		helper.assertBlockPresent(Blocks.STONE, origin.offset(1, 0, 0));
		helper.succeed();
	}

	@BulkTest
	public void protectionVetoIsHonoured(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_PICKAXE);
		BlockPos origin = new BlockPos(3, 3, 3);
		BlockPos protectedPos = helper.absolutePos(origin.offset(1, 0, 0));
		fill(helper, origin, 1, Blocks.STONE);

		Guard.protectedPos = protectedPos;
		try {
			mine(helper, player, origin);
		} finally {
			Guard.protectedPos = null;
		}

		helper.assertBlockPresent(Blocks.STONE, origin.offset(1, 0, 0));
		helper.assertBlockNotPresent(Blocks.STONE, origin.offset(-1, 0, 0));
		helper.succeed();
	}

	// ------------------------------------------------------- persisted state

	@BulkTest
	public void settingsSurviveTheWorldBeingReopened(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_PICKAXE);
		PlayerSettings.setCubeSize(player, 7);
		PlayerSettings.setCubeBelow(player, true);
		PlayerSettings.setTreeBelow(player, true);
		PlayerSettings.setCubeSameBlock(player, true);
		PlayerSettings.setTreeOtherLeaves(player, true);

		String saved = savedFile();
		// Drops everything held in memory and reads the world's file back.
		PlayerSettings.close();
		PlayerSettings.open(helper.getLevel().getServer());

		helper.assertTrue(PlayerSettings.isEnabled(player), "enabled was lost (" + player.getUUID() + "; " + saved + ")");
		helper.assertTrue(PlayerSettings.cubeSize(player) == 7, "cube size was lost: " + PlayerSettings.cubeSize(player));
		helper.assertTrue(PlayerSettings.cubeBelow(player), "cubeBelow was lost");
		helper.assertTrue(PlayerSettings.treeBelow(player), "treeBelow was lost");
		helper.assertTrue(PlayerSettings.cubeSameBlock(player), "cubeSameBlock was lost");
		helper.assertTrue(PlayerSettings.treeOtherLeaves(player), "treeOtherLeaves was lost");
		helper.succeed();
	}

	/** Where the settings file is and whether it exists, for failure messages. */
	private static String savedFile() {
		try {
			java.lang.reflect.Field field = PlayerSettings.class.getDeclaredField("file");
			field.setAccessible(true);
			java.nio.file.Path path = (java.nio.file.Path) field.get(null);
			return path + (path != null && java.nio.file.Files.exists(path)
					? " exists, " + java.nio.file.Files.size(path) + " bytes" : " missing");
		} catch (ReflectiveOperationException | java.io.IOException e) {
			return e.toString();
		}
	}

	@BulkTest
	public void aPlayerWithNothingSavedStartsFromTheDefaults(final TestContext helper) {
		resetConfig();
		ServerPlayer player = helper.makeMockServerPlayerInLevel();

		helper.assertTrue(!PlayerSettings.isEnabled(player), "a new player started enabled");
		helper.assertTrue(PlayerSettings.cubeSize(player) == config().defaultCubeSize, "a new player has a size of their own");
		helper.assertTrue(!PlayerSettings.cubeBelow(player) && !PlayerSettings.treeBelow(player),
				"a new player started with a below setting on");
		helper.assertTrue(!PlayerSettings.cubeSameBlock(player) && !PlayerSettings.treeOtherLeaves(player),
				"a new player started with a kind setting on");
		helper.succeed();
	}

	// BulkMine 1.3 only ever ran on 26.x, so only those builds can meet its settings.
	//? if fabric && >=26.1 {
	@BulkTest
	public void legacyAttachmentsExistBeforeAnyPlayerDataIsRead(final TestContext helper) {
		// Recorded at server start by AttachmentProbe, which is the only moment
		// this is observable -- see that class for why.
		helper.assertTrue(io.github.tsiw.bulkmine.test.fabric.AttachmentProbe.registeredBeforeServerStart,
				"the 1.3 attachment types were not registered during mod init, so "
						+ "settings saved by 1.3 would be discarded on world load");
		helper.succeed();
	}

	@BulkTest
	public void settingsSavedByOneThreeMoveIntoTheWorldsFile(final TestContext helper) {
		resetConfig();
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		io.github.tsiw.bulkmine.test.fabric.AttachmentProbe.attachLegacy(player, true, 5, false, true);

		io.github.tsiw.bulkmine.platform.fabric.LegacySettings.migrate(player);

		helper.assertTrue(PlayerSettings.isEnabled(player), "enabled was not carried over");
		helper.assertTrue(PlayerSettings.cubeSize(player) == 5, "cube size was not carried over");
		helper.assertTrue(!PlayerSettings.cubeBelow(player), "cubeBelow was not carried over");
		helper.assertTrue(PlayerSettings.treeBelow(player), "treeBelow was not carried over");
		helper.assertTrue(!io.github.tsiw.bulkmine.test.fabric.AttachmentProbe.hasLegacy(player), "the old values were left on the player");

		// A second join finds nothing to move and changes nothing.
		PlayerSettings.setCubeSize(player, 3);
		io.github.tsiw.bulkmine.platform.fabric.LegacySettings.migrate(player);
		helper.assertTrue(PlayerSettings.cubeSize(player) == 3, "a later join moved stale values back");
		helper.succeed();
	}
	//?}

	// ------------------------------------------------------------ config i/o

	@BulkTest
	public void shippedDefaultConfigMatchesTheWriter(final TestContext helper) throws IOException {
		String rendered = ConfigWriter.render(new BulkMineConfig());
		String shipped;
		try (InputStream in = io.github.tsiw.bulkmine.BulkMine.class.getResourceAsStream("/default-config.json")) {
			helper.assertTrue(in != null, "default-config.json is missing from the jar");
			shipped = new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}

		helper.assertTrue(normalise(shipped).equals(normalise(rendered)),
				"default-config.json has drifted from ConfigWriter.render()");
		helper.succeed();
	}

	@BulkTest
	public void writtenConfigKeepsCommentsAndValues(final TestContext helper) {
		BulkMineConfig config = new BulkMineConfig();
		config.server.defaultCubeSize = 5;
		config.server.tools.add(new BulkMineConfig.ToolEntry("example:paxel", List.of("pickaxe", "axe", "shovel")));
		config.server.blocks.blacklist.add("minecraft:gravel");
		config.client.hudCorner = "TOP_LEFT";

		String rendered = ConfigWriter.render(config);

		helper.assertTrue(rendered.contains("//  SERVER"), "server section comment was lost");
		helper.assertTrue(rendered.contains("//  CLIENT"), "client section comment was lost");
		helper.assertTrue(rendered.contains("\"defaultCubeSize\": 5,"), "defaultCubeSize was not written");
		helper.assertTrue(rendered.contains("\"example:paxel\""), "tool entry was not written");
		helper.assertTrue(rendered.contains("\"blacklist\": [\n        \"minecraft:gravel\"\n      ]"),
				"blacklist entry was not written");
		helper.assertTrue(rendered.contains("\"hudCorner\": \"TOP_LEFT\""), "client value was not written");
		// The whole point of the rework: block lists live in the file, not in code.
		helper.assertTrue(rendered.contains("\"minecraft:ancient_debris\""), "block lists were not written out");
		helper.succeed();
	}

	/**
	 * One config file is meant to move between every Minecraft version and
	 * loader. Ids this version does not have -- a block from a newer release,
	 * another mod's tool -- must be skipped in play but kept in the file, so a
	 * rewrite here (load, or any /bulkmine edit) does not strip them for the
	 * version that does have them.
	 */
	@BulkTest
	public void idsThisVersionLacksSurviveARewrite(final TestContext helper) {
		BulkMineConfig config = new BulkMineConfig();
		config.server.blocks.pickaxe.add("bulkmine_future:unobtainium");
		config.server.blocks.blacklist.add("bulkmine_future:glass");
		config.server.tools.add(new BulkMineConfig.ToolEntry("bulkmine_future:paxel", List.of("pickaxe")));
		config.server.durabilityWarningSound = "bulkmine_future:block.ding";
		String written = ConfigWriter.render(config);

		com.google.gson.stream.JsonReader json = new com.google.gson.stream.JsonReader(new java.io.StringReader(written));
		json.setLenient(true);
		BulkMineConfig reread = new com.google.gson.Gson().fromJson(
				com.google.gson.JsonParser.parseReader(json), BulkMineConfig.class);
		ConfigManager.replace(reread);
		ToolRegistry.reload(ConfigManager.get());
		BlockWhitelist.reload(ConfigManager.get());

		helper.assertTrue(ConfigWriter.render(reread).equals(written), "rewriting the file changed it");
		helper.assertTrue(BlockWhitelist.cubeRolesFor(Blocks.STONE.defaultBlockState()).contains(Role.PICKAXE),
				"the known entries stopped working");
		resetConfig();
		helper.succeed();
	}

	// ------------------------------------------------------------- plumbing

	/** Fresh defaults plus a toggled-on player holding {@code item}. */
	static ServerPlayer preparePlayer(final TestContext helper, final net.minecraft.world.item.Item item) {
		resetConfig();
		ServerPlayer player = helper.makeMockServerPlayerInLevel();

		// The mock player hard-codes gameMode() to CREATIVE, which would skip
		// drops and tool wear entirely. Clear the instant-build ability, which
		// is what both vanilla and this mod actually test against.
		player.getAbilities().instabuild = false;
		player.onUpdateAbilities();
		// Before 1.21.5 the game decides drops and tool wear by the game
		// mode instead, which the mock player starts in creative.
		//? if <1.21.5 {
		/*player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getAbilities().instabuild = false;
		player.onUpdateAbilities();
		*///?}

		player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(item));
		PlayerSettings.setEnabled(player, true);
		return player;
	}

	/** The toggle state in one string, for assertion messages. */
	private static String state(final ServerPlayer player) {
		return PlayerSettings.isEnabled(player) ? "on at " + PlayerSettings.cubeSize(player) : "off";
	}

	static BulkMineConfig.Server config() {
		return ConfigManager.get().server;
	}

	/**
	 * For tests that went through a command or the dial, which save the
	 * config: puts the defaults back on disk too, so the next run of the game
	 * from the same folder does not start with what the test left there.
	 */
	static void restoreConfigFile() {
		resetConfig();
		ConfigManager.save();
	}

	static void resetConfig() {
		// Replaces the live config without touching the file on disk.
		ConfigManager.replace(new BulkMineConfig());
		ToolRegistry.reload(ConfigManager.get());
		BlockWhitelist.reload(ConfigManager.get());
	}

	private static void registerTool(final net.minecraft.world.item.Item item, final Set<Role> roles) {
		config().tools.add(new BulkMineConfig.ToolEntry(
				net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).toString(),
				roles.stream().map(Role::serialized).toList()));
		ToolRegistry.reload(ConfigManager.get());
	}

	private static void fill(final TestContext helper, final BlockPos centre, final int radius, final Block block) {
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dy = -radius; dy <= radius; dy++) {
				for (int dz = -radius; dz <= radius; dz++) {
					helper.setBlock(centre.offset(dx, dy, dz), block);
				}
			}
		}
	}

	/** Breaks the block the way the game does, so event ordering is real. */
	static void mine(final TestContext helper, final ServerPlayer player, final BlockPos relative) {
		player.gameMode.destroyBlock(helper.absolutePos(relative));
	}

	private static void forEachOffset(final int radius, final OffsetAction action) {
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				action.accept(dx, dz);
			}
		}
	}

	private static String normalise(final String text) {
		return text.replace("\r\n", "\n").stripTrailing();
	}

	@FunctionalInterface
	private interface OffsetAction {
		void accept(int dx, int dz);
	}

	/**
	 * Stands in for a claim or protection mod. Registered once; inert unless a
	 * test sets {@link #protectedPos}.
	 */
	public static final class Guard {
		static BlockPos protectedPos;

		private Guard() {
		}

		/** Whether breaking here is refused, the way a claim plugin would refuse it. */
		public static boolean vetoes(final BlockPos pos) {
			return protectedPos != null && protectedPos.equals(pos);
		}

		/** On Forge and NeoForge, the test mod listens for the break event itself. */
		public static void install() {
			//? if fabric {
			net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents.BEFORE.register(
					(level, player, pos, state, blockEntity) -> !vetoes(pos));
			//?}
		}
	}

	static {
		Guard.install();
	}
}
