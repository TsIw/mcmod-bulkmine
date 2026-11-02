package io.github.tsiw.bulkmine.test;

import static io.github.tsiw.bulkmine.test.BulkMineGameTests.preparePlayer;

import io.github.tsiw.bulkmine.registry.BlockWhitelist;
import io.github.tsiw.bulkmine.registry.BlockWhitelist.TreeGroup;
import io.github.tsiw.bulkmine.state.PlayerSettings;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.phys.AABB;

/**
 * Measures, over many seeds, how much of a grown tree one swing leaves
 * behind. Not a pass/fail test: it writes a report to {@code bulkmine-survey/}
 * in the run directory and always succeeds.
 *
 * <p>What a tree "is" comes from the generator itself: whatever it placed is
 * that tree's, so a stem split in two by another fungus's cap still counts
 * as one tree, which a flood fill from the cut would never see.
 *
 * <p>Slow, so it only runs with {@code -Dbulkmine.survey=true}
 * ({@code gradlew runSurvey}); otherwise each test passes at once.
 */
public class TreeSurvey {
	private static final String EMPTY = "fabric-gametest-api-v1:empty";

	private static final boolean ENABLED = Boolean.getBoolean("bulkmine.survey");
	private static final int SEEDS = Integer.getInteger("bulkmine.survey.seeds", 100);
	private static final int FORESTS = Integer.getInteger("bulkmine.survey.forests", 25);
	/**
	 * Fungi per forest, in a 16 by 16 patch: the game puts eight per chunk in
	 * the nether forests. Each forest is regrown once per fungus, to cut that one.
	 */
	private static final int FOREST_SIZE = 8;

	private static final int REACH = 14;
	private static final int LOW = -6;
	private static final int HIGH = 44;
	private static final int SOIL = 12;

	// ------------------------------------------------------------ surveys

	@GameTest(structure = EMPTY, maxTicks = 20)
	public void surveyOverworldTrees(final GameTestHelper helper) {
		surveySingles(helper, "overworld-trees", 0, feature -> kind(feature).equals("TreeFeature"));
	}

	@GameTest(structure = EMPTY, maxTicks = 20)
	public void surveyMushroomsAndFungi(final GameTestHelper helper) {
		surveySingles(helper, "mushrooms-and-fungi", 1, feature -> kind(feature).startsWith("Huge"));
	}

	@GameTest(structure = EMPTY, maxTicks = 20)
	public void surveyFungusForests(final GameTestHelper helper) {
		if (!ENABLED) {
			helper.succeed();
			return;
		}
		ServerLevel level = helper.getLevel();
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_AXE);
		BlockPos base = site(2);
		List<String> report = new ArrayList<>();
		report.add("# fungus forests: " + FOREST_SIZE + " fungi each, " + FORESTS
				+ " forests, every fungus cut at its base once (treeBelow off)");

		for (ResourceKey<ConfiguredFeature<?, ?>> key : List.of(TreeFeatures.WARPED_FUNGUS, TreeFeatures.CRIMSON_FUNGUS)) {
			ConfiguredFeature<?, ?> feature = feature(level, key);
			Block nylium = soilFor(key, feature);
			for (boolean ceiling : new boolean[] {false, true}) {
				Tally tally = new Tally(key.identifier().getPath() + (ceiling ? " +ceiling" : ""), true);
				for (long forest = 0; forest < FORESTS; forest++) {
					for (int target = 0; target < FOREST_SIZE; target++) {
						forestTrial(level, player, base, feature, nylium, ceiling, forest, target, tally);
					}
				}
				report.add(tally.line());
			}
		}
		finish(helper, "fungus-forests", report);
	}

	private static void surveySingles(
			final GameTestHelper helper, final String name, final int index,
			final Predicate<ConfiguredFeature<?, ?>> which) {
		if (!ENABLED) {
			helper.succeed();
			return;
		}
		ServerLevel level = helper.getLevel();
		ServerPlayer player = preparePlayer(helper, Items.DIAMOND_AXE);
		BlockPos base = site(index);
		List<String> report = new ArrayList<>();
		report.add("# " + name + ": " + SEEDS + " seeds each."
				+ " A = cut the lowest log, treeBelow off.  B = cut halfway up, treeBelow on.");

		List<Holder.Reference<ConfiguredFeature<?, ?>>> features = level.registryAccess()
				.lookupOrThrow(Registries.CONFIGURED_FEATURE).listElements()
				.filter(ref -> which.test(ref.value()))
				.sorted(Comparator.comparing(ref -> ref.key().identifier().toString()))
				.toList();

		for (Holder.Reference<ConfiguredFeature<?, ?>> ref : features) {
			Block soil = soilFor(ref.key(), ref.value());
			for (boolean below : new boolean[] {false, true}) {
				Tally tally = new Tally(ref.key().identifier().getPath() + (below ? " B" : " A"), false);
				for (long seed = 0; seed < SEEDS; seed++) {
					singleTrial(level, player, base, ref.value(), soil, seed, below, tally);
				}
				report.add(tally.line());
			}
		}
		finish(helper, name, report);
	}

	// ------------------------------------------------------------ trials

	private static void singleTrial(
			final ServerLevel level, final ServerPlayer player, final BlockPos base,
			final ConfiguredFeature<?, ?> feature, final Block soil, final long seed, final boolean below,
			final Tally tally) {
		prepareGround(level, base, soil, false);
		Map<BlockPos, BlockState> before = snapshot(level, base, REACH, LOW, HIGH);
		tally.attempts++;
		if (!feature.place(level, level.getChunkSource().getGenerator(), RandomSource.create(seed), base)) {
			return;
		}
		Map<BlockPos, BlockState> owned = changes(level, before);

		BlockPos hit = pickHit(owned, base, below);
		if (hit == null) {
			return;
		}
		cutAndCount(level, player, base, hit, owned, List.of(), below, seed, tally);
	}

	static void forestTrial(
			final ServerLevel level, final ServerPlayer player, final BlockPos base,
			final ConfiguredFeature<?, ?> feature, final Block nylium, final boolean ceiling,
			final long forest, final int target, final Tally tally) {
		prepareGround(level, base, nylium, ceiling);

		// The same forest every time for this forest number, whichever fungus
		// is cut, so each fungus is measured standing among the same neighbours.
		RandomSource random = RandomSource.create(forest);
		List<Map<BlockPos, BlockState>> trees = new ArrayList<>();
		List<BlockPos> origins = new ArrayList<>();
		for (int i = 0; i < FOREST_SIZE; i++) {
			BlockPos origin = base.offset(random.nextInt(16) - 8, 0, random.nextInt(16) - 8);
			long seed = random.nextLong();
			// The generator clears the block it starts on, which would eat a
			// neighbour's stem.
			if (!level.getBlockState(origin).isAir()) {
				trees.add(null);
				origins.add(origin);
				continue;
			}
			Map<BlockPos, BlockState> before = snapshot(level, origin, 6, -1, 30);
			boolean grew = feature.place(level, level.getChunkSource().getGenerator(), RandomSource.create(seed), origin);
			trees.add(grew ? changes(level, before) : null);
			origins.add(origin);
		}

		Map<BlockPos, BlockState> owned = trees.get(target);
		tally.attempts++;
		if (owned == null || !owned.containsKey(origins.get(target))) {
			return;
		}
		List<Map<BlockPos, BlockState>> others = new ArrayList<>();
		for (int i = 0; i < trees.size(); i++) {
			if (i != target && trees.get(i) != null) {
				others.add(trees.get(i));
			}
		}
		cutAndCount(level, player, base, origins.get(target), owned, others, false,
				forest * 100 + target, tally);
	}

	/**
	 * Cuts {@code hit} and counts what of {@code owned} is still standing,
	 * sorted by why: logs the cut could never have reached through logs (a
	 * split stem), logs it could have, canopy held up by those leftover logs,
	 * canopy it could have reached, and canopy that never touched the tree.
	 */
	private static void cutAndCount(
			final ServerLevel level, final ServerPlayer player, final BlockPos base, final BlockPos hit,
			final Map<BlockPos, BlockState> owned, final List<Map<BlockPos, BlockState>> others,
			final boolean below, final long seed, final Tally tally) {
		TreeGroup group = BlockWhitelist.groupForLog(level.getBlockState(hit));
		if (group == null) {
			tally.noGroup++;
			return;
		}
		tally.trees++;

		Set<BlockPos> logs = new HashSet<>();
		Set<BlockPos> canopy = new HashSet<>();
		Set<BlockPos> roots = new HashSet<>();
		Set<BlockPos> other = new HashSet<>();
		for (Map.Entry<BlockPos, BlockState> entry : owned.entrySet()) {
			BlockState state = entry.getValue();
			if (group.isLog(state)) {
				logs.add(entry.getKey());
			} else if (group.isLeaf(state)) {
				canopy.add(entry.getKey());
			} else if (group.isRoot(state)) {
				roots.add(entry.getKey());
			} else if (entry.getKey().getY() >= base.getY() && !state.is(Blocks.LEAF_LITTER)) {
				// Soil the tree turned to dirt or podzol is not part of it, nor
				// the litter it scattered on the ground.
				other.add(entry.getKey());
			}
		}

		// Worked out before the cut, from the world as it stands.
		Set<BlockPos> throughLogs = flood(List.of(hit), base, pos -> group.isLog(level.getBlockState(pos)));
		Set<BlockPos> throughCanopy = flood(List.of(hit), base, pos -> {
			BlockState state = level.getBlockState(pos);
			return group.isLog(state) || group.isLeaf(state);
		});
		Set<BlockPos> joinedCanopy = flood(logs, base, canopy::contains);

		player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_AXE));
		PlayerSettings.setTreeBelow(player, below);
		player.gameMode.destroyBlock(hit);
		dropUnsupported(level, owned, other);

		List<BlockPos> logsLeft = standing(level, owned, logs);
		List<BlockPos> canopyLeft = standing(level, owned, canopy);
		List<BlockPos> rootsLeft = standing(level, owned, roots);
		List<BlockPos> otherLeft = standing(level, owned, other);

		int gapCanopy = 0;
		int gapOther = 0;
		int reachable = 0;
		for (BlockPos pos : logsLeft) {
			if (throughLogs.contains(pos)) {
				reachable++;
			} else if (throughCanopy.contains(pos)) {
				gapCanopy++;
			} else {
				gapOther++;
			}
		}

		Set<BlockPos> leftCanopySet = new HashSet<>(canopyLeft);
		Set<BlockPos> held = flood(logsLeft, base, leftCanopySet::contains);
		int heldCount = 0;
		int missed = 0;
		int isolated = 0;
		for (BlockPos pos : canopyLeft) {
			if (held.contains(pos)) {
				heldCount++;
			} else if (joinedCanopy.contains(pos)) {
				missed++;
			} else {
				isolated++;
			}
		}

		int overcutLogs = 0;
		int overcutCanopy = 0;
		for (Map<BlockPos, BlockState> neighbour : others) {
			for (Map.Entry<BlockPos, BlockState> entry : neighbour.entrySet()) {
				BlockState placed = entry.getValue();
				if (!owned.containsKey(entry.getKey()) && !level.getBlockState(entry.getKey()).is(placed.getBlock())) {
					if (group.isLog(placed)) {
						overcutLogs++;
					} else if (group.isLeaf(placed)) {
						overcutCanopy++;
					}
				}
			}
		}

		tally.add(seed, logsLeft.size(), gapCanopy, gapOther, reachable,
				canopyLeft.size(), heldCount, missed, isolated,
				below ? rootsLeft.size() : 0, below ? 0 : rootsLeft.size(), otherLeft.size(), overcutLogs, overcutCanopy,
				logsLeft.isEmpty() ? null : logsLeft.get(0).subtract(hit));

		discardDrops(level, base, player);
	}

	// ------------------------------------------------------------ the world

	/**
	 * The lowest log nearest the trunk's centre; or, for {@code halfway},
	 * the log halfway up that same column.
	 */
	private static BlockPos pickHit(final Map<BlockPos, BlockState> owned, final BlockPos base, final boolean halfway) {
		List<BlockPos> logs = owned.entrySet().stream()
				.filter(entry -> BlockWhitelist.groupForLog(entry.getValue()) != null)
				.map(Map.Entry::getKey).toList();
		if (logs.isEmpty()) {
			return null;
		}
		BlockPos lowest = logs.stream().min(Comparator.<BlockPos>comparingInt(BlockPos::getY)
				.thenComparingInt(pos -> horizontal(pos, base))).orElseThrow();
		if (!halfway) {
			return lowest;
		}
		int top = lowest.getY();
		while (owned.containsKey(new BlockPos(lowest.getX(), top + 1, lowest.getZ()))
				&& logs.contains(new BlockPos(lowest.getX(), top + 1, lowest.getZ()))) {
			top++;
		}
		return new BlockPos(lowest.getX(), (lowest.getY() + top) / 2, lowest.getZ());
	}

	/** Clears the site and lays soil over stone; a netherrack ceiling over half of it, if asked. */
	private static void prepareGround(final ServerLevel level, final BlockPos base, final Block soil, final boolean ceiling) {
		BlockState air = Blocks.AIR.defaultBlockState();
		for (BlockPos pos : BlockPos.betweenClosed(base.offset(-REACH, LOW, -REACH), base.offset(REACH, HIGH, REACH))) {
			if (!level.getBlockState(pos).isAir()) {
				level.setBlock(pos, air, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			}
		}
		for (int dx = -SOIL; dx <= SOIL; dx++) {
			for (int dz = -SOIL; dz <= SOIL; dz++) {
				level.setBlock(base.offset(dx, -1, dz), soil.defaultBlockState(), Block.UPDATE_CLIENTS);
				level.setBlock(base.offset(dx, -2, dz), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
				// A shelf at the height of a typical stem: fungi under it grow
				// through, leaving a gap where the netherrack is.
				if (ceiling && dx <= 0) {
					level.setBlock(base.offset(dx, 9, dz), Blocks.NETHERRACK.defaultBlockState(), Block.UPDATE_CLIENTS);
				}
			}
		}
		discardDrops(level, base, null);
	}

	/**
	 * Takes away what the next ticks would: vines and the like left hanging
	 * from nothing go one after another, top first.
	 */
	private static void dropUnsupported(
			final ServerLevel level, final Map<BlockPos, BlockState> owned, final Collection<BlockPos> positions) {
		boolean changed = true;
		while (changed) {
			changed = false;
			for (BlockPos pos : positions) {
				BlockState now = level.getBlockState(pos);
				if (now.is(owned.get(pos).getBlock()) && !now.canSurvive(level, pos)) {
					level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
					changed = true;
				}
			}
		}
	}

	/** Every block in a box, by position. */
	private static Map<BlockPos, BlockState> snapshot(
			final ServerLevel level, final BlockPos centre, final int reach, final int low, final int high) {
		Map<BlockPos, BlockState> states = new HashMap<>();
		for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-reach, low, -reach), centre.offset(reach, high, reach))) {
			states.put(pos.immutable(), level.getBlockState(pos));
		}
		return states;
	}

	/** What now stands where the snapshot had something else. */
	private static Map<BlockPos, BlockState> changes(final ServerLevel level, final Map<BlockPos, BlockState> before) {
		Map<BlockPos, BlockState> placed = new HashMap<>();
		for (Map.Entry<BlockPos, BlockState> entry : before.entrySet()) {
			BlockState now = level.getBlockState(entry.getKey());
			if (!now.isAir() && now != entry.getValue()) {
				placed.put(entry.getKey(), now);
			}
		}
		return placed;
	}

	/**
	 * Which of these positions still hold what the generator put there.
	 * Vines and the like that have lost their support only go on the next
	 * tick, so whatever can no longer survive counts as gone already.
	 */
	private static List<BlockPos> standing(
			final ServerLevel level, final Map<BlockPos, BlockState> owned, final Collection<BlockPos> positions) {
		List<BlockPos> left = new ArrayList<>();
		for (BlockPos pos : positions) {
			BlockState now = level.getBlockState(pos);
			if (now.is(owned.get(pos).getBlock()) && now.canSurvive(level, pos)) {
				left.add(pos);
			}
		}
		left.sort(Comparator.comparingInt(BlockPos::getY));
		return left;
	}

	private static Set<BlockPos> flood(
			final Collection<BlockPos> seeds, final BlockPos base, final Predicate<BlockPos> pass) {
		Set<BlockPos> seen = new HashSet<>(seeds);
		ArrayDeque<BlockPos> queue = new ArrayDeque<>(seeds);
		while (!queue.isEmpty()) {
			BlockPos current = queue.poll();
			for (BlockPos next : BlockPos.betweenClosed(current.offset(-1, -1, -1), current.offset(1, 1, 1))) {
				BlockPos pos = next.immutable();
				if (inSite(base, pos) && !seen.contains(pos) && pass.test(pos)) {
					seen.add(pos);
					queue.add(pos);
				}
			}
		}
		return seen;
	}

	private static void discardDrops(final ServerLevel level, final BlockPos base, final ServerPlayer player) {
		AABB box = new AABB(base.getX() - REACH - 2, base.getY() + LOW - 2, base.getZ() - REACH - 2,
				base.getX() + REACH + 3, base.getY() + HIGH + 3, base.getZ() + REACH + 3);
		for (Entity entity : level.getEntitiesOfClass(Entity.class, box,
				entity -> entity instanceof ItemEntity || entity instanceof ExperienceOrb)) {
			entity.discard();
		}
		if (player != null) {
			player.getInventory().clearContent();
		}
	}

	/**
	 * What generates it: TreeFeature, HugeFungusFeature, HugeRedMushroomFeature
	 * and so on. By class name because 26.3 folded the configured feature
	 * into the feature itself; the version test rewrites this one line.
	 */
	private static String kind(final ConfiguredFeature<?, ?> feature) {
		return feature.feature().getClass().getSimpleName();
	}

	static Block soilFor(final ResourceKey<ConfiguredFeature<?, ?>> key, final ConfiguredFeature<?, ?> feature) {
		String path = key.identifier().getPath();
		if (kind(feature).equals("HugeFungusFeature")) {
			return path.startsWith("warped") ? Blocks.WARPED_NYLIUM : Blocks.CRIMSON_NYLIUM;
		}
		if (!kind(feature).equals("TreeFeature")) {
			return Blocks.MYCELIUM;
		}
		return path.contains("mangrove") ? Blocks.MUD : Blocks.GRASS_BLOCK;
	}

	static ConfiguredFeature<?, ?> feature(final ServerLevel level, final ResourceKey<ConfiguredFeature<?, ?>> key) {
		return level.registryAccess().lookupOrThrow(Registries.CONFIGURED_FEATURE).getValueOrThrow(key);
	}

	/** Away from the tree tests' sites and from each other. */
	static BlockPos site(final int index) {
		return new BlockPos(40000 + index * 96, 100, 40000);
	}

	private static boolean inSite(final BlockPos base, final BlockPos pos) {
		int dy = pos.getY() - base.getY();
		return horizontal(base, pos) <= REACH && dy >= LOW && dy <= HIGH;
	}

	private static int horizontal(final BlockPos a, final BlockPos b) {
		return Math.max(Math.abs(a.getX() - b.getX()), Math.abs(a.getZ() - b.getZ()));
	}

	private static void finish(final GameTestHelper helper, final String name, final List<String> report) {
		for (String line : report) {
			System.out.println("[survey] " + line);
		}
		try {
			Path dir = Path.of("bulkmine-survey");
			Files.createDirectories(dir);
			Files.write(dir.resolve(name + ".txt"), report, StandardCharsets.UTF_8);
		} catch (IOException e) {
			helper.fail("could not write the survey report: " + e);
		}
		helper.succeed();
	}

	// ------------------------------------------------------------ tally

	/** Totals for one feature and mode. Block counts are summed over trees. */
	static final class Tally {
		private final String name;
		private final boolean forest;
		int attempts;
		int trees;
		int noGroup;
		int withLogs;
		int logs;
		int maxLogs;
		int gapCanopy;
		int gapOther;
		int reachable;
		int withCanopy;
		int canopy;
		int maxCanopy;
		int held;
		int missed;
		int isolated;
		int rootsLeft;
		int rootsByDesign;
		int other;
		int withOvercut;
		int overcutLogs;
		int overcutCanopy;
		long worstSeed = -1;
		int worstLogs = -1;
		int worstCanopy = -1;
		BlockPos worstExample;

		Tally(final String name, final boolean forest) {
			this.name = name;
			this.forest = forest;
		}

		void add(final long seed, final int logsLeft, final int gapCanopy, final int gapOther, final int reachable,
				final int canopyLeft, final int held, final int missed, final int isolated,
				final int rootsLeft, final int rootsByDesign, final int other,
				final int overcutLogs, final int overcutCanopy, final BlockPos example) {
			if (logsLeft > 0) {
				withLogs++;
			}
			logs += logsLeft;
			maxLogs = Math.max(maxLogs, logsLeft);
			this.gapCanopy += gapCanopy;
			this.gapOther += gapOther;
			this.reachable += reachable;
			if (canopyLeft - isolated > 0) {
				withCanopy++;
			}
			canopy += canopyLeft;
			maxCanopy = Math.max(maxCanopy, canopyLeft);
			this.held += held;
			this.missed += missed;
			this.isolated += isolated;
			this.rootsLeft += rootsLeft;
			this.rootsByDesign += rootsByDesign;
			this.other += other;
			if (overcutLogs + overcutCanopy > 0) {
				withOvercut++;
			}
			this.overcutLogs += overcutLogs;
			this.overcutCanopy += overcutCanopy;
			if (logsLeft > worstLogs || logsLeft == worstLogs && canopyLeft - isolated > worstCanopy) {
				worstLogs = logsLeft;
				worstCanopy = canopyLeft - isolated;
				worstSeed = seed;
				worstExample = example;
			}
		}

		String line() {
			StringBuilder line = new StringBuilder(String.format("%-34s trees %3d/%3d", name, trees, attempts));
			if (noGroup > 0) {
				line.append(" (").append(noGroup).append(" not a known tree)");
			}
			line.append(String.format(" | logs left in %3d trees: %4d blocks, max %3d [split by canopy %d, split otherwise %d, reachable %d]",
					withLogs, logs, maxLogs, gapCanopy, gapOther, reachable));
			line.append(String.format(" | canopy left in %3d trees: %4d blocks, max %3d [on leftover logs %d, out of reach %d, never touching %d]",
					withCanopy, canopy, maxCanopy, held, missed, isolated));
			line.append(String.format(" | roots left %d (by design %d) | other %d", rootsLeft, rootsByDesign, other));
			if (forest) {
				line.append(String.format(" | neighbours cut into in %d trees: logs %d, canopy %d",
						withOvercut, overcutLogs, overcutCanopy));
			}
			if (worstLogs > 0 || worstCanopy > 0) {
				line.append(" | worst seed ").append(worstSeed).append(" (logs ").append(worstLogs)
						.append(", canopy ").append(worstCanopy)
						.append(worstExample == null ? "" : ", first leftover log at " + worstExample.toShortString() + " from the cut")
						.append(")");
			}
			return line.toString();
		}
	}
}
