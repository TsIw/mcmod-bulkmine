package io.github.tsiw.bulkmine.command;

import io.github.tsiw.bulkmine.Role;
import io.github.tsiw.bulkmine.config.BulkMineConfig;
import io.github.tsiw.bulkmine.config.ConfigManager;
import io.github.tsiw.bulkmine.registry.BlockWhitelist;
import io.github.tsiw.bulkmine.registry.ToolRegistry;
import io.github.tsiw.bulkmine.state.PlayerSettings;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceArgument;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/**
 * {@code /bulkmine} -- per-player settings anyone can use, plus whitelist
 * management for whoever runs the server, so nobody has to hunt for another
 * mod's item ids by hand.
 */
public final class BulkMineCommand {
	private BulkMineCommand() {
	}

	private static final DynamicCommandExceptionType BAD_ROLE =
			new DynamicCommandExceptionType(name -> Component.translatable("bulkmine.command.error.bad_role", name));
	private static final SimpleCommandExceptionType EMPTY_HAND =
			new SimpleCommandExceptionType(Component.translatable("bulkmine.command.error.empty_hand"));
	private static final DynamicCommandExceptionType NOT_A_BLOCK =
			new DynamicCommandExceptionType(name -> Component.translatable("bulkmine.command.error.not_a_block", name));
	private static final DynamicCommandExceptionType BAD_KIND =
			new DynamicCommandExceptionType(name -> Component.translatable("bulkmine.command.error.bad_kind", name));
	private static final SimpleCommandExceptionType MIXED_KINDS =
			new SimpleCommandExceptionType(Component.translatable("bulkmine.command.error.mixed_kinds"));
	private static final DynamicCommandExceptionType BAD_SIZE =
			new DynamicCommandExceptionType(max -> Component.translatable("bulkmine.command.error.bad_size", max));

	/** Offers {@code all}, single roles, and continuations after a separator. */
	private static final SuggestionProvider<CommandSourceStack> ROLE_SUGGESTIONS = (context, builder) -> {
		String remaining = builder.getRemaining();
		int separator = Math.max(Math.max(remaining.lastIndexOf('|'), remaining.lastIndexOf(',')),
				remaining.lastIndexOf(' '));
		String prefix = separator < 0 ? "" : remaining.substring(0, separator + 1);
		String partial = remaining.substring(separator + 1).toLowerCase(Locale.ROOT);

		if (prefix.isEmpty() && "all".startsWith(partial)) {
			builder.suggest("all");
		}
		for (Role role : Role.values()) {
			if (role.serialized().startsWith(partial)) {
				builder.suggest(prefix + role.serialized());
			}
		}
		return builder.buildFuture();
	};

	public static void register(final CommandDispatcher<CommandSourceStack> dispatcher, final CommandBuildContext build) {
		LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("bulkmine");

		// Per-player, so no permission gate: this is the player's own setup.
		// There is no "toggle" here on purpose -- the key does the same job and
		// more, since it picks the size as well.
		root.then(Commands.literal("config")
				.executes(BulkMineCommand::showConfig)
				.then(Commands.literal("size")
						.then(Commands.argument("size", IntegerArgumentType.integer(1, 15))
								.executes(BulkMineCommand::setSize)))
				.then(Commands.literal("cubeBelow")
						.then(Commands.literal("on").executes(context -> setCubeBelow(context, true)))
						.then(Commands.literal("off").executes(context -> setCubeBelow(context, false))))
				.then(Commands.literal("treeBelow")
						.then(Commands.literal("on").executes(context -> setTreeBelow(context, true)))
						.then(Commands.literal("off").executes(context -> setTreeBelow(context, false))))
				.then(Commands.literal("cubeSameBlock")
						.then(Commands.literal("on").executes(context -> setCubeSameBlock(context, true)))
						.then(Commands.literal("off").executes(context -> setCubeSameBlock(context, false))))
				.then(Commands.literal("treeOtherLeaves")
						.then(Commands.literal("on").executes(context -> setTreeOtherLeaves(context, true)))
						.then(Commands.literal("off").executes(context -> setTreeOtherLeaves(context, false)))));

		root.then(Commands.literal("tool")
				.requires(BulkMineCommand::canManage)
				.then(Commands.literal("add")
						.then(Commands.literal("hand")
								.then(rolesArgument().executes(context -> addTool(
										context, heldItem(context).getItem(), roles(context)))))
						.then(Commands.argument("item", ResourceArgument.resource(build, Registries.ITEM))
								.then(rolesArgument().executes(context -> addTool(
										context, itemArgument(context), roles(context))))))
				.then(Commands.literal("remove")
						.then(Commands.literal("hand")
								.executes(context -> removeTool(context, heldItem(context).getItem(), Role.ALL)))
						.then(Commands.argument("item", ResourceArgument.resource(build, Registries.ITEM))
								.executes(context -> removeTool(context, itemArgument(context), Role.ALL))
								.then(rolesArgument().executes(context -> removeTool(
										context, itemArgument(context), roles(context))))))
				.then(Commands.literal("list").executes(BulkMineCommand::listTools)));

		root.then(Commands.literal("block")
				.requires(BulkMineCommand::canManage)
				.then(Commands.literal("add")
						.then(Commands.literal("hand")
								.then(kindsArgument().executes(context -> addBlock(
										context, heldBlock(context), kinds(context)))))
						.then(Commands.argument("block", ResourceArgument.resource(build, Registries.BLOCK))
								.then(kindsArgument().executes(context -> addBlock(
										context, blockArgument(context), kinds(context))))))
				.then(Commands.literal("remove")
						.then(Commands.literal("hand")
								.executes(context -> removeBlock(context, heldBlock(context))))
						.then(Commands.argument("block", ResourceArgument.resource(build, Registries.BLOCK))
								.executes(context -> removeBlock(context, blockArgument(context)))))
				.then(Commands.literal("deny")
						.then(Commands.literal("hand")
								.executes(context -> denyBlock(context, heldBlock(context), true)))
						.then(Commands.argument("block", ResourceArgument.resource(build, Registries.BLOCK))
								.executes(context -> denyBlock(context, blockArgument(context), true))))
				.then(Commands.literal("allow")
						.then(Commands.literal("hand")
								.executes(context -> denyBlock(context, heldBlock(context), false)))
						.then(Commands.argument("block", ResourceArgument.resource(build, Registries.BLOCK))
								.executes(context -> denyBlock(context, blockArgument(context), false))))
				.then(Commands.literal("list").executes(BulkMineCommand::listBlocks)));

		root.then(Commands.literal("reload")
				.requires(BulkMineCommand::canManage)
				.executes(BulkMineCommand::reload));

		dispatcher.register(root);
	}

	/**
	 * Single players are their own operator, so gating on a permission level
	 * would lock these commands away in any world without cheats enabled.
	 */
	public static boolean canManage(final CommandSourceStack source) {
		MinecraftServer server = source.getServer();
		if (server != null && server.isSingleplayer()) {
			return true;
		}
		//? if >=1.21.11 {
		return Commands.LEVEL_GAMEMASTERS.check(source.permissions());
		//?} else
		/*return source.hasPermission(Commands.LEVEL_GAMEMASTERS);*/
	}

	private static RequiredArgumentBuilder<CommandSourceStack, String> rolesArgument() {
		// Greedy, as the last argument: a word stops at | and , so the joined
		// form would never parse.
		return Commands.argument("roles", StringArgumentType.greedyString()).suggests(ROLE_SUGGESTIONS);
	}

	// ------------------------------------------------------ per-player state

	private static int setSize(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		ServerPlayer player = context.getSource().getPlayerOrException();
		int size = IntegerArgumentType.getInteger(context, "size");
		int max = ConfigManager.get().server.maxCubeSize;

		if (size % 2 == 0 || size > max) {
			throw BAD_SIZE.create(max);
		}

		PlayerSettings.setCubeSize(player, size);
		context.getSource().sendSuccess(() -> Component.translatable("bulkmine.command.size.set", size), false);
		return size;
	}

	private static int setCubeBelow(final CommandContext<CommandSourceStack> context, final boolean below)
			throws CommandSyntaxException {
		PlayerSettings.setCubeBelow(context.getSource().getPlayerOrException(), below);
		context.getSource().sendSuccess(() -> Component.translatable(
				below ? "bulkmine.command.cube_below.on" : "bulkmine.command.cube_below.off"), false);
		return 1;
	}

	private static int setTreeBelow(final CommandContext<CommandSourceStack> context, final boolean below)
			throws CommandSyntaxException {
		PlayerSettings.setTreeBelow(context.getSource().getPlayerOrException(), below);
		context.getSource().sendSuccess(() -> Component.translatable(
				below ? "bulkmine.command.tree_below.on" : "bulkmine.command.tree_below.off"), false);
		return 1;
	}

	private static int setCubeSameBlock(final CommandContext<CommandSourceStack> context, final boolean same)
			throws CommandSyntaxException {
		PlayerSettings.setCubeSameBlock(context.getSource().getPlayerOrException(), same);
		context.getSource().sendSuccess(() -> Component.translatable(
				same ? "bulkmine.command.cube_same_block.on" : "bulkmine.command.cube_same_block.off"), false);
		return 1;
	}

	private static int setTreeOtherLeaves(final CommandContext<CommandSourceStack> context, final boolean other)
			throws CommandSyntaxException {
		PlayerSettings.setTreeOtherLeaves(context.getSource().getPlayerOrException(), other);
		context.getSource().sendSuccess(() -> Component.translatable(
				other ? "bulkmine.command.tree_other_leaves.on" : "bulkmine.command.tree_other_leaves.off"), false);
		return 1;
	}

	/** Your own settings first, then the server values that constrain them. */
	private static int showConfig(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		ServerPlayer player = context.getSource().getPlayerOrException();
		BulkMineConfig.Server server = ConfigManager.get().server;
		CommandSourceStack source = context.getSource();

		source.sendSuccess(() -> Component.translatable("bulkmine.command.config.header"), false);
		line(source, "bulk mining", PlayerSettings.isEnabled(player) ? "on" : "off");
		line(source, "cube size", String.valueOf(PlayerSettings.cubeSize(player)));
		line(source, "cubeBelow", PlayerSettings.cubeBelow(player) ? "on" : "off");
		line(source, "treeBelow", PlayerSettings.treeBelow(player) ? "on" : "off");
		line(source, "cubeSameBlock", PlayerSettings.cubeSameBlock(player) ? "on" : "off");
		line(source, "treeOtherLeaves", PlayerSettings.treeOtherLeaves(player) ? "on" : "off");

		source.sendSuccess(() -> Component.translatable("bulkmine.command.config.server"), false);
		line(source, "enabled", String.valueOf(server.enabled));
		line(source, "defaultCubeSize", String.valueOf(server.defaultCubeSize));
		line(source, "toggleSizes", server.toggleSizes.toString());
		line(source, "maxCubeSize", String.valueOf(server.maxCubeSize));
		line(source, "breakLeaves", server.breakLeaves + " (distance " + server.leafDistance + ")");
		line(source, "maxLogs / maxLeaves", server.maxLogs + " / " + server.maxLeaves);
		line(source, "distinguishPlacedLeaves", String.valueOf(server.distinguishPlacedLeaves));
		line(source, "rootRadius / maxRoots", server.rootRadius + " / " + server.maxRoots);
		line(source, "treeRadius", server.treeRadius + " (horizontal)");
		line(source, "aggregateDrops", String.valueOf(server.aggregateDrops));
		line(source, "allowWhileSneaking", String.valueOf(server.allowWhileSneaking));
		line(source, "requireCorrectTool", String.valueOf(server.requireCorrectTool));
		line(source, "durabilityChance", server.durabilityChance + "%");
		line(source, "durabilityWarningSound",
				server.durabilityWarningSound.isBlank() ? "(none)" : server.durabilityWarningSound);
		return 1;
	}

	private static void line(final CommandSourceStack source, final String label, final String value) {
		source.sendSuccess(() -> Component.literal("  " + label + ": " + value), false);
	}

	// ---------------------------------------------------------------- tools

	private static int addTool(final CommandContext<CommandSourceStack> context, final Item item, final Set<Role> roles) {
		String id = BuiltInRegistries.ITEM.getKey(item).toString();
		BulkMineConfig config = ConfigManager.get();

		Set<Role> merged = EnumSet.copyOf(roles);
		config.server.tools.stream()
				.filter(entry -> id.equals(entry.item))
				.findFirst()
				.ifPresent(entry -> entry.roles.stream().map(Role::byName)
						.filter(java.util.Objects::nonNull).forEach(merged::add));
		config.server.tools.removeIf(entry -> id.equals(entry.item));
		config.server.tools.add(new BulkMineConfig.ToolEntry(id, serialise(merged)));

		persist();
		context.getSource().sendSuccess(
				() -> Component.translatable("bulkmine.command.tool.added", id, describe(merged)), true);
		return 1;
	}

	private static int removeTool(final CommandContext<CommandSourceStack> context, final Item item, final Set<Role> roles) {
		String id = BuiltInRegistries.ITEM.getKey(item).toString();
		BulkMineConfig config = ConfigManager.get();

		BulkMineConfig.ToolEntry existing = config.server.tools.stream()
				.filter(entry -> id.equals(entry.item))
				.findFirst()
				.orElse(null);
		if (existing == null) {
			context.getSource().sendFailure(Component.translatable("bulkmine.command.tool.not_registered", id));
			return 0;
		}

		existing.roles.removeIf(name -> {
			Role role = Role.byName(name);
			return role != null && roles.contains(role);
		});
		if (existing.roles.isEmpty()) {
			config.server.tools.remove(existing);
		}

		persist();
		context.getSource().sendSuccess(() -> Component.translatable("bulkmine.command.tool.removed", id), true);
		return 1;
	}

	private static int listTools(final CommandContext<CommandSourceStack> context) {
		Map<Item, Set<Role>> tools = ToolRegistry.configuredTools();
		if (tools.isEmpty()) {
			context.getSource().sendSuccess(() -> Component.translatable("bulkmine.command.tool.list.empty"), false);
			return 0;
		}

		context.getSource().sendSuccess(
				() -> Component.translatable("bulkmine.command.tool.list.header", tools.size()), false);
		tools.forEach((item, roles) -> line(context.getSource(),
				BuiltInRegistries.ITEM.getKey(item).toString(), describe(roles)));
		return tools.size();
	}

	// --------------------------------------------------------------- blocks

	/**
	 * What a block can be added as: the tools that may start a bulk break on
	 * it, which combine freely, or a place in the custom tree, which stands
	 * alone. The two are independent -- adding a block's tools never moves it
	 * in or out of a tree, and adding it to the tree leaves its tools alone.
	 */
	private enum BlockKind {
		PICKAXE(Role.PICKAXE),
		SHOVEL(Role.SHOVEL),
		AXE(Role.AXE),
		HOE(Role.HOE),
		SHEARS(Role.SHEARS),
		LOG(null),
		LEAVES(null);

		private final Role role;

		BlockKind(final Role role) {
			this.role = role;
		}

		String serialized() {
			return name().toLowerCase(Locale.ROOT);
		}

		boolean isTree() {
			return role == null;
		}

		static BlockKind byName(final String name) {
			String lower = name.toLowerCase(Locale.ROOT);
			for (BlockKind kind : values()) {
				if (kind.serialized().equals(lower)) {
					return kind;
				}
			}
			return null;
		}
	}

	private static final SuggestionProvider<CommandSourceStack> KIND_SUGGESTIONS = (context, builder) -> {
		String remaining = builder.getRemaining();
		int separator = Math.max(Math.max(remaining.lastIndexOf('|'), remaining.lastIndexOf(',')),
				remaining.lastIndexOf(' '));
		String prefix = separator < 0 ? "" : remaining.substring(0, separator + 1);
		String partial = remaining.substring(separator + 1).toLowerCase(Locale.ROOT);

		for (BlockKind kind : BlockKind.values()) {
			// Only the tools continue after a separator.
			if (kind.serialized().startsWith(partial) && (prefix.isEmpty() || !kind.isTree())) {
				builder.suggest(prefix + kind.serialized());
			}
		}
		return builder.buildFuture();
	};

	private static RequiredArgumentBuilder<CommandSourceStack, String> kindsArgument() {
		return Commands.argument("kinds", StringArgumentType.greedyString()).suggests(KIND_SUGGESTIONS);
	}

	/** One tree kind, or tools joined by {@code |} or {@code ,}. */
	private static Set<BlockKind> kinds(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		String raw = StringArgumentType.getString(context, "kinds");
		EnumSet<BlockKind> parsed = EnumSet.noneOf(BlockKind.class);

		for (String token : raw.split("[|,\\s]+")) {
			String trimmed = token.trim();
			if (trimmed.isEmpty()) {
				continue;
			}
			BlockKind kind = BlockKind.byName(trimmed);
			if (kind == null) {
				throw BAD_KIND.create(trimmed);
			}
			parsed.add(kind);
		}

		if (parsed.isEmpty()) {
			throw BAD_KIND.create(raw);
		}
		if (parsed.size() > 1 && parsed.stream().anyMatch(BlockKind::isTree)) {
			throw MIXED_KINDS.create();
		}
		return parsed;
	}

	/**
	 * Sets the block to exactly these tools, taking it off the lists of the
	 * others; or puts it in the custom tree as a log or a leaf. A block a
	 * file-managed tree claims may have its tools set, but not be put in the
	 * custom tree: that tree is edited in the file, and the custom one would
	 * otherwise reach into it.
	 */
	private static int addBlock(
			final CommandContext<CommandSourceStack> context, final Block block, final Set<BlockKind> kinds) {
		String id = BuiltInRegistries.BLOCK.getKey(block).toString();
		boolean tree = kinds.stream().anyMatch(BlockKind::isTree);
		if (tree && refuseFileTree(context, block, id)) {
			return 0;
		}

		BulkMineConfig.Blocks blocks = ConfigManager.get().server.blocks;
		blocks.blacklist.remove(id);
		for (BlockKind kind : BlockKind.values()) {
			if (kind.isTree() != tree) {
				continue;
			}
			List<String> list = listFor(blocks, kind);
			if (kinds.contains(kind)) {
				if (!list.contains(id)) {
					list.add(id);
				}
			} else {
				list.remove(id);
			}
		}

		persist();
		String described = kinds.stream().map(BlockKind::serialized).collect(Collectors.joining("|"));
		context.getSource().sendSuccess(
				() -> Component.translatable("bulkmine.command.block.added", id, described), true);
		return 1;
	}

	/**
	 * What the dial does with a block: lists it for exactly these tools, and
	 * for none of the others. With no tools at all it is taken off every
	 * list, and blacklisted if a tree would still lend it its own tools --
	 * after which nothing bulk breaks it, which is what an empty choice
	 * means. A tree's membership is never touched.
	 *
	 * @return whether the block ended up blacklisted
	 */
	public static boolean setBlockTools(final Block block, final Set<Role> roles) {
		String id = BuiltInRegistries.BLOCK.getKey(block).toString();
		BulkMineConfig.Blocks blocks = ConfigManager.get().server.blocks;
		blocks.blacklist.remove(id);
		for (Role role : Role.values()) {
			List<String> list = blocks.listFor(role);
			if (roles.contains(role)) {
				if (!list.contains(id)) {
					list.add(id);
				}
			} else {
				list.remove(id);
			}
		}
		persist();

		if (roles.isEmpty() && !BlockWhitelist.rolesFor(block.defaultBlockState()).isEmpty()) {
			blocks.blacklist.add(id);
			persist();
			return true;
		}
		return false;
	}

	private static int removeBlock(final CommandContext<CommandSourceStack> context, final Block block) {
		String id = BuiltInRegistries.BLOCK.getKey(block).toString();
		BulkMineConfig.Blocks blocks = ConfigManager.get().server.blocks;

		boolean found = false;
		for (BlockKind kind : BlockKind.values()) {
			found |= listFor(blocks, kind).remove(id);
		}
		// Roots are only ever listed by hand, but taking one out is harmless.
		found |= blocks.customTree.roots.remove(id);

		if (!found) {
			if (refuseFileTree(context, block, id)) {
				return 0;
			}
			context.getSource().sendFailure(Component.translatable("bulkmine.command.block.not_listed", id));
			return 0;
		}

		persist();
		context.getSource().sendSuccess(() -> Component.translatable("bulkmine.command.block.removed", id), true);
		return 1;
	}

	/** Reports and returns true when a file-managed tree owns this block. */
	private static boolean refuseFileTree(
			final CommandContext<CommandSourceStack> context, final Block block, final String id) {
		BlockWhitelist.TreeGroup owner = BlockWhitelist.fileTreeOwning(block.defaultBlockState());
		if (owner == null) {
			return false;
		}
		context.getSource().sendFailure(Component.translatable("bulkmine.command.block.in_tree", id, owner.label()));
		return true;
	}

	private static int denyBlock(final CommandContext<CommandSourceStack> context, final Block block, final boolean deny) {
		String id = BuiltInRegistries.BLOCK.getKey(block).toString();
		List<String> blacklist = ConfigManager.get().server.blocks.blacklist;

		if (deny) {
			if (!blacklist.contains(id)) {
				blacklist.add(id);
			}
		} else {
			blacklist.remove(id);
		}

		persist();
		context.getSource().sendSuccess(() -> Component.translatable(
				deny ? "bulkmine.command.block.denied" : "bulkmine.command.block.allowed", id), true);
		return 1;
	}

	private static int listBlocks(final CommandContext<CommandSourceStack> context) {
		BulkMineConfig.Blocks blocks = ConfigManager.get().server.blocks;
		CommandSourceStack source = context.getSource();

		source.sendSuccess(() -> Component.translatable("bulkmine.command.block.list.header"), false);
		for (Role role : Role.values()) {
			line(source, role.serialized(), blocks.listFor(role).size() + " entries");
		}
		line(source, "trees", blocks.trees.stream()
				.map(tree -> tree.name.isBlank() ? "?" : tree.name)
				.collect(Collectors.joining(", ")));
		line(source, "customTree", blocks.customTree.logs.size() + " logs, "
				+ blocks.customTree.leaves.size() + " leaves, "
				+ blocks.customTree.roots.size() + " roots");
		line(source, "blacklist", blocks.blacklist.isEmpty()
				? "(empty)" : String.join(", ", blocks.blacklist));
		source.sendSuccess(() -> Component.translatable("bulkmine.command.block.list.hint"), false);
		return 1;
	}

	private static List<String> listFor(final BulkMineConfig.Blocks blocks, final BlockKind kind) {
		return switch (kind) {
			case LOG -> blocks.customTree.logs;
			case LEAVES -> blocks.customTree.leaves;
			default -> blocks.listFor(kind.role);
		};
	}

	// ---------------------------------------------------------------- misc

	private static int reload(final CommandContext<CommandSourceStack> context) {
		ConfigManager.load();
		ToolRegistry.reload(ConfigManager.get());
		BlockWhitelist.reload(ConfigManager.get());
		context.getSource().sendSuccess(() -> Component.translatable("bulkmine.command.reloaded"), true);
		return 1;
	}

	private static void persist() {
		ConfigManager.save();
		ToolRegistry.reload(ConfigManager.get());
		BlockWhitelist.reload(ConfigManager.get());
	}

	// ------------------------------------------------------------- plumbing

	private static ItemStack heldItem(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		ItemStack held = context.getSource().getPlayerOrException().getMainHandItem();
		if (held.isEmpty()) {
			throw EMPTY_HAND.create();
		}
		return held;
	}

	private static Block heldBlock(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		ItemStack held = heldItem(context);
		if (!(held.getItem() instanceof BlockItem blockItem)) {
			throw NOT_A_BLOCK.create(BuiltInRegistries.ITEM.getKey(held.getItem()).toString());
		}
		return blockItem.getBlock();
	}

	private static Item itemArgument(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		Holder.Reference<Item> holder = ResourceArgument.getResource(context, "item", Registries.ITEM);
		return holder.value();
	}

	private static Block blockArgument(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		Holder.Reference<Block> holder = ResourceArgument.getResource(context, "block", Registries.BLOCK);
		return holder.value();
	}

	/** Accepts {@code all}, a single role, or roles joined by {@code |} or {@code ,}. */
	private static Set<Role> roles(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		String raw = StringArgumentType.getString(context, "roles");
		EnumSet<Role> parsed = EnumSet.noneOf(Role.class);

		for (String token : raw.split("[|,\\s]+")) {
			String trimmed = token.trim();
			if (trimmed.isEmpty()) {
				continue;
			}
			if (trimmed.equalsIgnoreCase("all")) {
				parsed.addAll(Role.ALL);
				continue;
			}

			Role role = Role.byName(trimmed);
			if (role == null) {
				throw BAD_ROLE.create(trimmed);
			}
			parsed.add(role);
		}

		if (parsed.isEmpty()) {
			throw BAD_ROLE.create(raw);
		}
		return parsed;
	}

	private static List<String> serialise(final Set<Role> roles) {
		List<String> names = new ArrayList<>();
		for (Role role : Role.values()) {
			if (roles.contains(role)) {
				names.add(role.serialized());
			}
		}
		return names;
	}

	private static String describe(final Set<Role> roles) {
		return roles.size() == Role.ALL.size()
				? "all"
				: serialise(roles).stream().collect(Collectors.joining("|"));
	}
}
