package io.github.tsiw.bulkmine.state;

import io.github.tsiw.bulkmine.BulkMine;
import io.github.tsiw.bulkmine.config.ConfigManager;
import io.github.tsiw.bulkmine.platform.Platform;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Per-player state, owned by the server and kept in the world's own folder,
 * so it survives relogging and death. The client never decides these values;
 * it is told what they are.
 *
 * <p>One file per world, {@code data/bulkmine-players.json}, rather than any
 * loader's own per-player storage: Fabric, Forge and NeoForge each store
 * player data differently, and differently again across Minecraft versions,
 * and the same world should keep its settings whichever one loads it.
 */
public final class PlayerSettings {
	private PlayerSettings() {
	}

	/** One player's values. Null where they have never chosen. */
	public static final class Entry {
		boolean enabled;
		/**
		 * Absent until the player sets one, so raising {@code defaultCubeSize}
		 * in the config still moves everyone who has not chosen for themselves.
		 */
		Integer cubeSize;
		/**
		 * Whether the cube takes the layers below the cursor too, and whether
		 * felling and clearing go below the block that was hit. Off until the
		 * player turns them on, with no server-side default to follow: a
		 * default that could move would change someone's digging without
		 * their asking.
		 */
		boolean cubeBelow;
		boolean treeBelow;
		/**
		 * Whether the cube takes only blocks of the kind that was hit, and
		 * whether felling and clearing take other trees' leaves too. Off, as
		 * the two above, and for the same reason; absent from files written
		 * before they existed, which reads as off.
		 */
		boolean cubeSameBlock;
		boolean treeOtherLeaves;

		public Entry() {
		}

		public Entry(final boolean enabled, final Integer cubeSize, final boolean cubeBelow, final boolean treeBelow) {
			this.enabled = enabled;
			this.cubeSize = cubeSize;
			this.cubeBelow = cubeBelow;
			this.treeBelow = treeBelow;
		}
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final String FILE = "data/bulkmine-players.json";

	private static final Map<UUID, Entry> ENTRIES = new HashMap<>();
	private static Path file;

	/** Reads the world's file. Called as the server starts. */
	public static synchronized void open(final MinecraftServer server) {
		ENTRIES.clear();
		file = server.getWorldPath(LevelResource.ROOT).resolve(FILE);
		if (!Files.exists(file)) {
			return;
		}
		try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			Map<UUID, Entry> read = GSON.fromJson(reader, new TypeToken<Map<UUID, Entry>>() { }.getType());
			if (read != null) {
				ENTRIES.putAll(read);
			}
		} catch (IOException | RuntimeException e) {
			BulkMine.LOGGER.error("Could not read {}; players start from the defaults", file, e);
		}
	}

	/** Whether a world's file is open, between {@link #open} and {@link #close}. */
	public static synchronized boolean isOpen() {
		return file != null;
	}

	public static synchronized void close() {
		ENTRIES.clear();
		file = null;
	}

	/** Whether the player has anything saved yet. */
	public static synchronized boolean isKnown(final ServerPlayer player) {
		return find(player) != null;
	}

	/** Takes values saved some other way, by an older version of the mod. */
	public static synchronized void adopt(final ServerPlayer player, final Entry entry) {
		ENTRIES.put(player.getUUID(), entry);
		save();
	}

	private static Entry entry(final ServerPlayer player) {
		openFor(player);
		return ENTRIES.computeIfAbsent(player.getUUID(), id -> new Entry());
	}

	private static Entry find(final ServerPlayer player) {
		openFor(player);
		return ENTRIES.get(player.getUUID());
	}

	/**
	 * Opens the player's world's file if nothing has yet. The loaders call
	 * {@link #open} as a server starts, but not every server says it is
	 * starting: Forge 1.21's game test server fires no start event at all.
	 */
	private static void openFor(final ServerPlayer player) {
		if (file == null && player.level().getServer() != null) {
			open(player.level().getServer());
		}
	}

	/** Written through a temporary file, so a crash mid-write never leaves half a file. */
	private static void save() {
		if (file == null) {
			return;
		}
		try {
			Files.createDirectories(file.getParent());
			Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
			try (Writer writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
				GSON.toJson(ENTRIES, writer);
			}
			Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException e) {
			BulkMine.LOGGER.error("Could not save {}", file, e);
		}
	}

	public static synchronized boolean isEnabled(final ServerPlayer player) {
		Entry entry = find(player);
		return entry != null && entry.enabled;
	}

	public static void setEnabled(final ServerPlayer player, final boolean enabled) {
		synchronized (PlayerSettings.class) {
			entry(player).enabled = enabled;
			save();
		}
		sync(player);
	}

	/**
	 * Steps the toggle key on: off, then each of the configured sizes in turn,
	 * then off again. A size the list does not mention -- one set by hand with
	 * {@code /bulkmine config size} -- turns off on the next press, which is
	 * also what happens at the end of the list.
	 *
	 * <p>Writes both values before syncing, so the client is never shown a
	 * half-applied state.
	 */
	public static void cycle(final ServerPlayer player) {
		List<Integer> sizes = ConfigManager.get().server.toggleSizes;
		synchronized (PlayerSettings.class) {
			int next = 0;
			if (isEnabled(player)) {
				int current = sizes.indexOf(cubeSize(player));
				// A size that is not a step of the cycle has no next step, so the
				// press falls off the end the same way the last size does.
				next = current < 0 ? sizes.size() : current + 1;
			}

			Entry entry = entry(player);
			if (next >= sizes.size()) {
				entry.enabled = false;
			} else {
				entry.enabled = true;
				entry.cubeSize = sizes.get(next);
			}
			save();
		}
		sync(player);
	}

	/**
	 * The player's size, clamped to whatever the server currently allows. Until
	 * they change it -- with the toggle key or the command -- this is just the
	 * server's starting value, and moving that in the config moves them with it.
	 */
	public static synchronized int cubeSize(final ServerPlayer player) {
		Entry entry = find(player);
		int size = entry == null || entry.cubeSize == null ? ConfigManager.get().server.defaultCubeSize : entry.cubeSize;
		return Math.min(size, ConfigManager.get().server.maxCubeSize);
	}

	public static void setCubeSize(final ServerPlayer player, final int size) {
		synchronized (PlayerSettings.class) {
			entry(player).cubeSize = size;
			save();
		}
		sync(player);
	}

	/**
	 * Not part of the state sent to the client, so the HUD and the network
	 * protocol stay as they were and older clients keep working.
	 */
	public static synchronized boolean cubeBelow(final ServerPlayer player) {
		Entry entry = find(player);
		return entry != null && entry.cubeBelow;
	}

	public static synchronized void setCubeBelow(final ServerPlayer player, final boolean below) {
		entry(player).cubeBelow = below;
		save();
	}

	public static synchronized boolean treeBelow(final ServerPlayer player) {
		Entry entry = find(player);
		return entry != null && entry.treeBelow;
	}

	public static synchronized void setTreeBelow(final ServerPlayer player, final boolean below) {
		entry(player).treeBelow = below;
		save();
	}

	public static synchronized boolean cubeSameBlock(final ServerPlayer player) {
		Entry entry = find(player);
		return entry != null && entry.cubeSameBlock;
	}

	public static synchronized void setCubeSameBlock(final ServerPlayer player, final boolean same) {
		entry(player).cubeSameBlock = same;
		save();
	}

	public static synchronized boolean treeOtherLeaves(final ServerPlayer player) {
		Entry entry = find(player);
		return entry != null && entry.treeOtherLeaves;
	}

	public static synchronized void setTreeOtherLeaves(final ServerPlayer player, final boolean other) {
		entry(player).treeOtherLeaves = other;
		save();
	}

	/**
	 * Players whose own client asked for bulk breaking only while they sneak.
	 * A client setting, so it is not saved here: each client says it again
	 * as it joins, and it is forgotten as the player leaves.
	 */
	private static final Set<UUID> SNEAK_ONLY = ConcurrentHashMap.newKeySet();

	public static boolean sneakOnly(final ServerPlayer player) {
		return SNEAK_ONLY.contains(player.getUUID());
	}

	public static void setSneakOnly(final ServerPlayer player, final boolean only) {
		if (only) {
			SNEAK_ONLY.add(player.getUUID());
		} else {
			SNEAK_ONLY.remove(player.getUUID());
		}
	}

	public static void forget(final ServerPlayer player) {
		SNEAK_ONLY.remove(player.getUUID());
	}

	/** Pushes the authoritative values to the client's HUD. */
	public static void sync(final ServerPlayer player) {
		// Mock players in game tests have no connection to send down.
		if (player.connection == null) {
			return;
		}
		if (Platform.get().canSendState(player)) {
			Platform.get().sendState(player, isEnabled(player), cubeSize(player));
		}
	}
}
