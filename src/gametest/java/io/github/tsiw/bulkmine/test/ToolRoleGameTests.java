package io.github.tsiw.bulkmine.test;

import static io.github.tsiw.bulkmine.test.BulkMineGameTests.config;
import static io.github.tsiw.bulkmine.test.BulkMineGameTests.mine;
import static io.github.tsiw.bulkmine.test.BulkMineGameTests.preparePlayer;

import io.github.tsiw.bulkmine.Role;
import io.github.tsiw.bulkmine.config.BulkMineConfig;
import io.github.tsiw.bulkmine.config.ConfigManager;
import io.github.tsiw.bulkmine.registry.BlockWhitelist;
import io.github.tsiw.bulkmine.registry.ToolRegistry;
import io.github.tsiw.bulkmine.test.harness.BulkTest;
import io.github.tsiw.bulkmine.test.harness.TestContext;
import java.util.EnumSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Which tools may start a bulk break on which blocks, now that every tool
 * has its own list: the block decides what the swing does, the lists decide
 * who may swing.
 */
public class ToolRoleGameTests {
	// ---------------------------------------------------------- recognition

	@BulkTest
	public void hoesAndShearsHoldTheirOwnRoles(final TestContext helper) {
		BulkMineGameTests.resetConfig();
		helper.assertTrue(ToolRegistry.rolesOf(new ItemStack(Items.DIAMOND_HOE)).equals(EnumSet.of(Role.HOE)),
				"a hoe was " + ToolRegistry.rolesOf(new ItemStack(Items.DIAMOND_HOE)));
		helper.assertTrue(ToolRegistry.rolesOf(new ItemStack(Items.SHEARS)).equals(EnumSet.of(Role.SHEARS)),
				"shears were " + ToolRegistry.rolesOf(new ItemStack(Items.SHEARS)));
		helper.succeed();
	}

	@BulkTest
	public void appropriateToolsFollowTheGamesTags(final TestContext helper) {
		BulkMineGameTests.resetConfig();
		expectAppropriate(helper, Blocks.STONE, EnumSet.of(Role.PICKAXE));
		expectAppropriate(helper, Blocks.DIRT, EnumSet.of(Role.SHOVEL));
		expectAppropriate(helper, Blocks.OAK_PLANKS, EnumSet.of(Role.AXE));
		expectAppropriate(helper, Blocks.HAY_BLOCK, EnumSet.of(Role.HOE));
		expectAppropriate(helper, Blocks.OAK_LEAVES, EnumSet.of(Role.HOE, Role.SHEARS));
		expectAppropriate(helper, byId("minecraft:white_wool"), EnumSet.of(Role.SHEARS));
		helper.succeed();
	}

	// ------------------------------------------------------------- defaults

	@BulkTest
	public void newDefaultsAreListed(final TestContext helper) {
		BulkMineGameTests.resetConfig();
		expectRoles(helper, byId("minecraft:cyan_terracotta"), EnumSet.of(Role.PICKAXE));
		expectRoles(helper, Blocks.RAW_IRON_BLOCK, EnumSet.of(Role.PICKAXE));
		expectRoles(helper, Blocks.DEAD_BRAIN_CORAL_BLOCK, EnumSet.of(Role.PICKAXE));
		expectRoles(helper, Blocks.GLOWSTONE, EnumSet.of(Role.PICKAXE));
		expectRoles(helper, Blocks.FARMLAND, EnumSet.of(Role.SHOVEL));
		expectRoles(helper, Blocks.MOSS_BLOCK, EnumSet.of(Role.SHOVEL, Role.HOE));
		expectRoles(helper, Blocks.SCULK, EnumSet.of(Role.HOE));
		// Crafted blocks still stay out until someone lists them.
		expectRoles(helper, Blocks.OAK_PLANKS, EnumSet.noneOf(Role.class));
		helper.succeed();
	}

	@BulkTest
	public void treesFallBackToTheirOwnTools(final TestContext helper) {
		BulkMineGameTests.resetConfig();
		expectRoles(helper, Blocks.OAK_LOG, EnumSet.of(Role.AXE));
		expectRoles(helper, Blocks.OAK_LEAVES, EnumSet.of(Role.HOE, Role.SHEARS));
		expectRoles(helper, Blocks.RED_MUSHROOM_BLOCK, EnumSet.of(Role.AXE));
		expectRoles(helper, Blocks.MANGROVE_ROOTS, EnumSet.of(Role.AXE));
		helper.succeed();
	}

	// ------------------------------------------------------------- swinging

	@BulkTest
	public void hoeDigsMossAsACube(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_HOE);
		BlockPos origin = new BlockPos(3, 3, 3);
		fill(helper, origin, Blocks.MOSS_BLOCK);

		mine(helper, player, origin);

		helper.assertBlockNotPresent(Blocks.MOSS_BLOCK, origin.offset(1, 0, 1));
		helper.assertBlockNotPresent(Blocks.MOSS_BLOCK, origin.offset(-1, 1, 0));
		helper.assertBlockPresent(Blocks.MOSS_BLOCK, origin.offset(0, -1, 0));
		helper.succeed();
	}

	@BulkTest
	public void axeDigsPlanksOnlyOnceListed(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_AXE);
		BlockPos origin = new BlockPos(3, 3, 3);
		fill(helper, origin, Blocks.OAK_PLANKS);

		mine(helper, player, origin);
		helper.assertBlockPresent(Blocks.OAK_PLANKS, origin.offset(1, 0, 0));

		config().blocks.axe.add("minecraft:oak_planks");
		BlockWhitelist.reload(ConfigManager.get());
		BlockPos second = origin.offset(1, 0, 0);
		mine(helper, player, second);

		// A cube, not a tree: planks are on no tree, so the axe digs.
		helper.assertBlockNotPresent(Blocks.OAK_PLANKS, second.offset(0, 1, 1));
		helper.assertBlockNotPresent(Blocks.OAK_PLANKS, second.offset(-1, 0, -1));
		helper.succeed();
	}

	@BulkTest
	public void pickaxeListedOnALogFellsTheTree(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_PICKAXE);
		config().blocks.pickaxe.add("minecraft:oak_log");
		BlockWhitelist.reload(ConfigManager.get());
		column(helper, Blocks.OAK_LOG);

		mine(helper, player, new BlockPos(3, 1, 3));

		for (int y = 2; y <= 5; y++) {
			helper.assertBlockNotPresent(Blocks.OAK_LOG, new BlockPos(3, y, 3));
		}
		helper.succeed();
	}

	@BulkTest
	public void listingALogTakesTheAxeAwayUnlessListedToo(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_AXE);
		config().blocks.pickaxe.add("minecraft:oak_log");
		BlockWhitelist.reload(ConfigManager.get());
		column(helper, Blocks.OAK_LOG);

		mine(helper, player, new BlockPos(3, 1, 3));
		helper.assertBlockPresent(Blocks.OAK_LOG, new BlockPos(3, 2, 3));

		config().blocks.axe.add("minecraft:oak_log");
		BlockWhitelist.reload(ConfigManager.get());
		mine(helper, player, new BlockPos(3, 2, 3));
		helper.assertBlockNotPresent(Blocks.OAK_LOG, new BlockPos(3, 4, 3));
		helper.succeed();
	}

	@BulkTest
	public void blacklistStillWinsOverEveryTool(final TestContext helper) {
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_AXE);
		config().blocks.blacklist.add("minecraft:oak_log");
		BlockWhitelist.reload(ConfigManager.get());
		column(helper, Blocks.OAK_LOG);

		mine(helper, player, new BlockPos(3, 1, 3));

		helper.assertBlockPresent(Blocks.OAK_LOG, new BlockPos(3, 2, 3));
		helper.succeed();
	}

	// ------------------------------------------------------------- commands

	@BulkTest
	public void blockAddSetsToolsWithoutTouchingTheTree(final TestContext helper) {
		BulkMineGameTests.resetConfig();
		net.minecraft.commands.Commands commands = helper.getLevel().getServer().getCommands();
		net.minecraft.commands.CommandSourceStack server = helper.getLevel().getServer().createCommandSourceStack();
		BulkMineConfig.Blocks blocks = config().blocks;

		commands.performPrefixedCommand(server, "bulkmine block add minecraft:oak_planks axe|hoe");
		helper.assertTrue(blocks.axe.contains("minecraft:oak_planks") && blocks.hoe.contains("minecraft:oak_planks"),
				"axe|hoe did not list the planks");
		helper.assertTrue(!blocks.customTree.logs.contains("minecraft:oak_planks"),
				"axe made the planks a custom log");

		commands.performPrefixedCommand(server, "bulkmine block add minecraft:oak_planks shears");
		helper.assertTrue(blocks.shears.contains("minecraft:oak_planks") && !blocks.axe.contains("minecraft:oak_planks")
				&& !blocks.hoe.contains("minecraft:oak_planks"), "the tools were not replaced");

		// A file-managed tree's log may take tools...
		commands.performPrefixedCommand(server, "bulkmine block add minecraft:oak_log pickaxe|axe");
		helper.assertTrue(blocks.pickaxe.contains("minecraft:oak_log") && blocks.axe.contains("minecraft:oak_log"),
				"a tree's log could not take tools");
		// ...but still not a place in the custom tree.
		commands.performPrefixedCommand(server, "bulkmine block add minecraft:oak_log log");
		helper.assertTrue(!blocks.customTree.logs.contains("minecraft:oak_log"),
				"a file-managed log joined the custom tree");

		commands.performPrefixedCommand(server, "bulkmine block remove minecraft:oak_log");
		helper.assertTrue(!blocks.pickaxe.contains("minecraft:oak_log") && !blocks.axe.contains("minecraft:oak_log"),
				"remove left the log's tools behind");

		BulkMineGameTests.restoreConfigFile();
		helper.succeed();
	}

	// ------------------------------------------------------------- plumbing

	private static void expectRoles(final TestContext helper, final Block block, final Set<Role> expected) {
		Set<Role> actual = BlockWhitelist.rolesFor(block.defaultBlockState());
		helper.assertTrue(actual.equals(expected), block + " took " + actual + ", expected " + expected);
	}

	private static void expectAppropriate(final TestContext helper, final Block block, final Set<Role> expected) {
		Set<Role> actual = BlockWhitelist.appropriateRoles(block.defaultBlockState());
		helper.assertTrue(actual.equals(expected), block + " suits " + actual + ", expected " + expected);
	}

	/** By id, for the dyed blocks 26.2 no longer names one by one. */
	private static Block byId(final String id) {
		return BuiltInRegistries.BLOCK.getOptional(Identifier.tryParse(id)).orElseThrow();
	}

	private static void fill(final TestContext helper, final BlockPos centre, final Block block) {
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = -1; dy <= 1; dy++) {
				for (int dz = -1; dz <= 1; dz++) {
					helper.setBlock(centre.offset(dx, dy, dz), block);
				}
			}
		}
	}

	/** A bare trunk five high at (3, 1..5, 3). */
	private static void column(final TestContext helper, final Block log) {
		for (int y = 1; y <= 5; y++) {
			helper.setBlock(new BlockPos(3, y, 3), log);
		}
	}
}
