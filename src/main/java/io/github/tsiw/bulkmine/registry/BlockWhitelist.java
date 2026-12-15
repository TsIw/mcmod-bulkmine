package io.github.tsiw.bulkmine.registry;

import io.github.tsiw.bulkmine.BulkMine;
import io.github.tsiw.bulkmine.Role;
import io.github.tsiw.bulkmine.config.BulkMineConfig;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Which blocks bulk breaking may touch, and how.
 *
 * <p>Everything comes from the config -- nothing is baked into the mod -- so a
 * player can drop any single block, naturally generated ones included, by
 * deleting its line. The blacklist overrides all of it.
 *
 * <p>Trees are groups: a log, its leaves and its roots. Felling never crosses
 * from one group into another, which is what stops a dark oak eating the huge
 * mushroom beside it. The command-managed custom group is one more group,
 * looked up last, so a block the file assigns to a tree always wins.
 */
public final class BlockWhitelist {
	private BlockWhitelist() {
	}

	/** Per tool, the blocks registered for it. A role missing here lists nothing. */
	private static volatile Map<Role, Matcher> byRole = Map.of();
	private static volatile Matcher blacklist = Matcher.EMPTY;
	/** File-managed trees in file order, then the custom group. */
	private static volatile List<TreeGroup> groups = List.of();

	public static void reload(final BulkMineConfig config) {
		BulkMineConfig.Blocks blocks = config.server.blocks;
		Map<Role, Matcher> lists = new EnumMap<>(Role.class);
		for (Role role : Role.values()) {
			lists.put(role, Matcher.of(blocks.listFor(role), role.serialized()));
		}
		byRole = lists;
		blacklist = Matcher.of(blocks.blacklist, "blacklist");

		List<TreeGroup> loaded = new ArrayList<>();
		for (BulkMineConfig.Tree tree : blocks.trees) {
			String label = "trees." + (tree.name.isBlank() ? "?" : tree.name);
			loaded.add(TreeGroup.of(tree, label, false));
		}
		loaded.add(TreeGroup.of(blocks.customTree, "customTree", true));
		groups = List.copyOf(loaded);
	}

	/** The tree this block is a log of, or null. The first group listing it wins. */
	public static TreeGroup groupForLog(final BlockState state) {
		if (blacklist.test(state)) {
			return null;
		}
		for (TreeGroup group : groups) {
			if (group.logs.test(state)) {
				return group;
			}
		}
		return null;
	}

	/** The tree this block is a root of, or null. The first group listing it wins. */
	public static TreeGroup groupForRoot(final BlockState state) {
		if (blacklist.test(state)) {
			return null;
		}
		for (TreeGroup group : groups) {
			if (group.roots.test(state)) {
				return group;
			}
		}
		return null;
	}

	/**
	 * Every tree that lists this block as a leaf. Unlike logs a leaf may belong
	 * to several -- shroomlight grows on both nether fungi -- and clearing from
	 * one follows the leaves of all of them.
	 */
	public static List<TreeGroup> groupsForLeaf(final BlockState state) {
		if (blacklist.test(state)) {
			return List.of();
		}
		List<TreeGroup> found = new ArrayList<>();
		for (TreeGroup group : groups) {
			if (group.leaves.test(state)) {
				found.add(group);
			}
		}
		return found;
	}

	/** Every tree, file-managed ones first, then the custom group. */
	public static List<TreeGroup> allGroups() {
		return groups;
	}

	/**
	 * The file-managed tree that already claims this block in any role, or
	 * null. Commands refuse such blocks: adding one to the custom group would
	 * let it reach into that tree.
	 */
	public static TreeGroup fileTreeOwning(final BlockState state) {
		for (TreeGroup group : groups) {
			if (!group.custom && group.contains(state)) {
				return group;
			}
		}
		return null;
	}

	/**
	 * The tools that may start a bulk break on this block, or an empty set
	 * when it is off limits. What the break then does follows from the block,
	 * not the tool: a log is felled, a leaf or root clears from there, and
	 * anything else is dug as a cube.
	 *
	 * <p>A block on any of the per-tool lists takes exactly the tools it is
	 * listed for. A block of a tree that is on none of them falls back to the
	 * game's own idea of the right tool -- an axe for a log, a hoe or shears
	 * for leaves -- so trees work without listing anything.
	 */
	public static Set<Role> rolesFor(final BlockState state) {
		if (blacklist.test(state)) {
			return EnumSet.noneOf(Role.class);
		}
		Set<Role> listed = listedRoles(state);
		if (!listed.isEmpty()) {
			return listed;
		}

		EnumSet<Role> fallback = EnumSet.noneOf(Role.class);
		boolean log = false;
		boolean member = false;
		for (TreeGroup group : groups) {
			if (group.logs.test(state)) {
				log = true;
			}
			member |= group.contains(state);
		}
		if (!member) {
			return fallback;
		}
		if (log) {
			fallback.add(Role.AXE);
		}
		fallback.addAll(appropriateRoles(state));
		return fallback;
	}

	/**
	 * The tools that may dig this block as part of a cube. Anything belonging
	 * to a tree is excluded even for a tool listed for it: trees are felled,
	 * so digging beside one never eats it.
	 */
	public static Set<Role> cubeRolesFor(final BlockState state) {
		for (TreeGroup group : groups) {
			if (group.contains(state)) {
				return EnumSet.noneOf(Role.class);
			}
		}
		return rolesFor(state);
	}

	/** The per-tool lists that name this block, blacklist aside. */
	public static Set<Role> listedRoles(final BlockState state) {
		EnumSet<Role> roles = EnumSet.noneOf(Role.class);
		for (Map.Entry<Role, Matcher> entry : byRole.entrySet()) {
			if (entry.getValue().test(state)) {
				roles.add(entry.getKey());
			}
		}
		return roles;
	}

	/**
	 * The tools the game itself counts as right for this block, from its
	 * {@code mineable} tags -- plus shears for the blocks they cut quickly.
	 * Swords are fast on leaves too but deliberately do not count, or a
	 * missed swing in a fight would clear the canopy.
	 */
	public static Set<Role> appropriateRoles(final BlockState state) {
		EnumSet<Role> roles = EnumSet.noneOf(Role.class);
		if (state.is(BlockTags.MINEABLE_WITH_PICKAXE)) {
			roles.add(Role.PICKAXE);
		}
		if (state.is(BlockTags.MINEABLE_WITH_AXE)) {
			roles.add(Role.AXE);
		}
		if (state.is(BlockTags.MINEABLE_WITH_SHOVEL)) {
			roles.add(Role.SHOVEL);
		}
		if (state.is(BlockTags.MINEABLE_WITH_HOE)) {
			roles.add(Role.HOE);
		}
		if (state.is(BlockTags.LEAVES) || state.is(BlockTags.WOOL) || state.is(Blocks.COBWEB)) {
			roles.add(Role.SHEARS);
		}
		return roles;
	}

	/** Whether this block is a log, leaf or root of any tree. */
	public static boolean isTreeMember(final BlockState state) {
		for (TreeGroup group : groups) {
			if (group.contains(state)) {
				return true;
			}
		}
		return false;
	}

	public static boolean isBlacklisted(final BlockState state) {
		return blacklist.test(state);
	}

	/**
	 * One tree: the blocks felling may follow once it has started on one of
	 * them. Every test also honours the blacklist, so a blacklisted block in
	 * the middle of a tree stops the search there.
	 */
	public static final class TreeGroup {
		private final String label;
		private final boolean custom;
		private final Matcher logs;
		private final Matcher leaves;
		private final Matcher roots;

		private TreeGroup(final String label, final boolean custom,
				final Matcher logs, final Matcher leaves, final Matcher roots) {
			this.label = label;
			this.custom = custom;
			this.logs = logs;
			this.leaves = leaves;
			this.roots = roots;
		}

		static TreeGroup of(final BulkMineConfig.Tree tree, final String label, final boolean custom) {
			return new TreeGroup(label, custom,
					Matcher.of(tree.logs, label + ".logs"),
					Matcher.of(tree.leaves, label + ".leaves"),
					Matcher.of(tree.roots, label + ".roots"));
		}

		public boolean isLog(final BlockState state) {
			return logs.test(state) && !blacklist.test(state);
		}

		public boolean isLeaf(final BlockState state) {
			return leaves.test(state) && !blacklist.test(state);
		}

		public boolean isRoot(final BlockState state) {
			return roots.test(state) && !blacklist.test(state);
		}

		/** For messages: {@code trees.oak}, or {@code customTree}. */
		public String label() {
			return label;
		}

		private boolean contains(final BlockState state) {
			return logs.test(state) || leaves.test(state) || roots.test(state);
		}
	}

	/**
	 * A resolved list of config entries. Concrete block ids are looked up once;
	 * tag references stay as tags and are tested against the live state, since
	 * datapacks can change what a tag contains after this runs.
	 */
	private record Matcher(Set<Block> blocks, List<TagKey<Block>> tags) {
		static final Matcher EMPTY = new Matcher(Set.of(), List.of());

		static Matcher of(final List<String> entries, final String listName) {
			Set<Block> blocks = new HashSet<>();
			List<TagKey<Block>> tags = new ArrayList<>();

			for (String entry : entries) {
				if (entry == null || entry.isBlank()) {
					continue;
				}

				String trimmed = entry.trim();
				if (trimmed.startsWith("#")) {
					Identifier id = Identifier.tryParse(trimmed.substring(1));
					if (id == null) {
						BulkMine.LOGGER.warn("blocks.{}: malformed tag \"{}\"", listName, trimmed);
					} else {
						tags.add(TagKey.create(Registries.BLOCK, id));
					}
					continue;
				}

				Identifier id = Identifier.tryParse(trimmed);
				if (id == null) {
					BulkMine.LOGGER.warn("blocks.{}: malformed block id \"{}\"", listName, trimmed);
					continue;
				}

				Block block = BuiltInRegistries.BLOCK.getOptional(id).orElse(null);
				if (block == null) {
					BulkMine.LOGGER.warn("blocks.{}: unknown block \"{}\", skipping", listName, trimmed);
				} else {
					blocks.add(block);
				}
			}

			return new Matcher(blocks, tags);
		}

		boolean test(final BlockState state) {
			if (blocks.contains(state.getBlock())) {
				return true;
			}
			for (TagKey<Block> tag : tags) {
				if (state.is(tag)) {
					return true;
				}
			}
			return false;
		}
	}
}
