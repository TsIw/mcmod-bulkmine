package io.github.tsiw.bulkmine.platform.fabric;

import io.github.tsiw.bulkmine.BulkMine;
import io.github.tsiw.bulkmine.state.PlayerSettings;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.level.ServerPlayer;

/**
 * Settings saved by BulkMine 1.3 and earlier, which kept them in Fabric's
 * per-player attachments instead of the world's own file. The types still
 * have to be registered, or the game would throw the saved values away
 * ("Found unknown attachment type bulkmine:enabled") before they could be
 * moved across.
 */
public final class LegacySettings {
	private LegacySettings() {
	}

	private static final AttachmentType<Boolean> ENABLED = bool("enabled");
	private static final AttachmentType<Integer> CUBE_SIZE = AttachmentRegistry.<Integer>builder()
			.persistent(Codec.INT).copyOnDeath().buildAndRegister(BulkMine.id("cube_size"));
	private static final AttachmentType<Boolean> CUBE_BELOW = bool("cube_below");
	private static final AttachmentType<Boolean> TREE_BELOW = bool("tree_below");

	private static AttachmentType<Boolean> bool(final String name) {
		return AttachmentRegistry.<Boolean>builder()
				.persistent(Codec.BOOL).copyOnDeath().buildAndRegister(BulkMine.id(name));
	}

	/**
	 * Forces the types above to exist. They register from this class's static
	 * initialiser, which only runs once something touches the class -- and it
	 * has to have run before the server reads any player data.
	 */
	public static void init() {
	}

	/** Moves a joining player's old values into the world's file, once. */
	public static void migrate(final ServerPlayer player) {
		boolean any = player.hasAttached(ENABLED) || player.hasAttached(CUBE_SIZE)
				|| player.hasAttached(CUBE_BELOW) || player.hasAttached(TREE_BELOW);
		if (!any) {
			return;
		}
		if (!PlayerSettings.isKnown(player)) {
			PlayerSettings.adopt(player, new PlayerSettings.Entry(
					Boolean.TRUE.equals(player.getAttached(ENABLED)),
					player.getAttached(CUBE_SIZE),
					Boolean.TRUE.equals(player.getAttached(CUBE_BELOW)),
					Boolean.TRUE.equals(player.getAttached(TREE_BELOW))));
			BulkMine.LOGGER.info("Moved {}'s BulkMine settings into the world's file", player.getName().getString());
		}
		player.removeAttached(ENABLED);
		player.removeAttached(CUBE_SIZE);
		player.removeAttached(CUBE_BELOW);
		player.removeAttached(TREE_BELOW);
	}
}
