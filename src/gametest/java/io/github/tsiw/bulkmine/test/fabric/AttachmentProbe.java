package io.github.tsiw.bulkmine.test.fabric;

import io.github.tsiw.bulkmine.BulkMine;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.impl.attachment.AttachmentRegistryImpl;
import net.minecraft.server.level.ServerPlayer;

/**
 * Watches for the attachment types that BulkMine 1.3 saved settings in being
 * registered too late, and lets tests put such settings on a player.
 *
 * <p>They live in a static initialiser, which Java only runs when something
 * first touches the class. Every reference to it in mod init used to be inside
 * a lambda, so the first touch was the first player joining -- by which point
 * the server had already read and discarded that player's saved values,
 * logging "Found unknown attachment type bulkmine:enabled". Nothing about that
 * failure is visible from inside a test that has itself already touched the
 * class, so the check has to happen from a mod initialiser of its own, before
 * the server is up.
 *
 * <p>Development only: this class ships with the game tests, never in the mod.
 */
public final class AttachmentProbe implements ModInitializer {
	/** Whether the types existed by the time the server started. */
	public static volatile boolean registeredBeforeServerStart;

	@Override
	public void onInitialize() {
		ServerLifecycleEvents.SERVER_STARTING.register(server ->
				registeredBeforeServerStart =
						AttachmentRegistryImpl.get(BulkMine.id("enabled")) != null
								&& AttachmentRegistryImpl.get(BulkMine.id("cube_size")) != null);
	}

	@SuppressWarnings("unchecked")
	private static <T> AttachmentType<T> type(final String name) {
		return (AttachmentType<T>) AttachmentRegistryImpl.get(BulkMine.id(name));
	}

	/** Gives the player settings the way BulkMine 1.3 saved them. */
	public static void attachLegacy(
			final ServerPlayer player, final boolean enabled, final int cubeSize,
			final boolean cubeBelow, final boolean treeBelow) {
		player.setAttached(AttachmentProbe.<Boolean>type("enabled"), enabled);
		player.setAttached(AttachmentProbe.<Integer>type("cube_size"), cubeSize);
		player.setAttached(AttachmentProbe.<Boolean>type("cube_below"), cubeBelow);
		player.setAttached(AttachmentProbe.<Boolean>type("tree_below"), treeBelow);
	}

	public static boolean hasLegacy(final ServerPlayer player) {
		return player.hasAttached(type("enabled")) || player.hasAttached(type("cube_size"))
				|| player.hasAttached(type("cube_below")) || player.hasAttached(type("tree_below"));
	}
}
