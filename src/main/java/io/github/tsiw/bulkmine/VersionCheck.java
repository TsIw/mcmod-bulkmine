package io.github.tsiw.bulkmine;

import io.github.tsiw.bulkmine.net.BulkMinePayloads.DialRequest;
import io.github.tsiw.bulkmine.platform.Platform;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Tells a player who connects with an older BulkMine than the server's which
 * version the server runs, so they know to update.
 *
 * <p>How old the client is shows in what it can do: one without the dial
 * channel is 1.4 or older, and is told as it joins. From 1.5.1 the client's
 * first word on the dial channel is its version ({@link DialRequest#ACTION_HELLO});
 * one whose first word is anything else is 1.5.0, which had the dial but did
 * not say. The message is put together here, in the player's language, since
 * an older client has none of the words for it.
 */
public final class VersionCheck {
	private VersionCheck() {
	}

	/** Players this connection has heard from on the dial channel. */
	private static final Set<UUID> HEARD = ConcurrentHashMap.newKeySet();

	private static String modVersion;

	/**
	 * This mod's version, without the loader and Minecraft part after the "+".
	 * Read from a file the build fills in: the loaders' ways of asking differ
	 * from one version to the next.
	 */
	public static String modVersion() {
		if (modVersion == null) {
			String version = readVersion();
			int plus = version.indexOf('+');
			modVersion = plus < 0 ? version : version.substring(0, plus);
		}
		return modVersion;
	}

	private static String readVersion() {
		// A name no other mod uses: on Fabric the class loader looks through every mod.
		try (InputStream in = VersionCheck.class.getResourceAsStream("/bulkmine-version.txt")) {
			if (in != null) {
				return new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
			}
		} catch (IOException e) {
			// Fall through.
		}
		return "0.0.0";
	}

	/** "1.5.1" as one number that compares the same way: 1005001. */
	public static int encode(final String version) {
		String[] parts = version.split("[.\\-+]");
		int value = 0;
		for (int i = 0; i < 3; i++) {
			int part = 0;
			if (i < parts.length) {
				try {
					part = Math.min(999, Integer.parseInt(parts[i]));
				} catch (NumberFormatException e) {
					part = 0;
				}
			}
			value = value * 1000 + part;
		}
		return value;
	}

	public static String decode(final int value) {
		return value / 1_000_000 + "." + value / 1000 % 1000 + "." + value % 1000;
	}

	/** As a player joins: a client with BulkMine but no dial is 1.4 or older. */
	public static void onJoin(final ServerPlayer player) {
		HEARD.remove(player.getUUID());
		if (player.connection == null) {
			return;
		}
		Platform platform = Platform.get();
		if (platform.canSendState(player) && !platform.canSendDial(player)) {
			notify(player, null);
		}
	}

	/**
	 * Every dial request passes here first. Returns true for the version
	 * itself, which needs nothing more.
	 */
	public static boolean onDialRequest(final ServerPlayer player, final DialRequest request) {
		boolean hello = request.action() == DialRequest.ACTION_HELLO;
		// Mock players in game tests: no one to tell.
		if (player.connection == null) {
			return hello;
		}
		boolean first = HEARD.add(player.getUUID());
		if (hello) {
			if (request.value() < encode(modVersion())) {
				notify(player, decode(request.value()));
			}
			return true;
		}
		if (first) {
			// The dial without a word of its version: 1.5.0.
			notify(player, null);
		}
		return false;
	}

	public static void forget(final ServerPlayer player) {
		HEARD.remove(player.getUUID());
	}

	private static void notify(final ServerPlayer player, final String clientVersion) {
		String language = language(player);
		if (language == null) {
			// Not known on this server: both.
			send(player, message("en_us", modVersion(), clientVersion));
			send(player, message("ja_jp", modVersion(), clientVersion));
		} else {
			send(player, message(language, modVersion(), clientVersion));
		}
	}

	private static void send(final ServerPlayer player, final String text) {
		player.sendSystemMessage(Component.literal(text).withStyle(ChatFormatting.YELLOW));
	}

	/** The message, in Japanese for a Japanese client and in English otherwise. */
	public static String message(final String language, final String serverVersion, final String clientVersion) {
		if (language != null && language.startsWith("ja")) {
			return "このサーバーは BulkMine v" + serverVersion + " を使用しています。アップデートしてください。"
					+ (clientVersion == null ? "" : "（お使いのバージョン: v" + clientVersion + "）");
		}
		return "This server uses BulkMine v" + serverVersion + ". Please update."
				+ (clientVersion == null ? "" : " (yours: v" + clientVersion + ")");
	}

	/** The client's language, or null where the server does not keep it (before 1.20.2). */
	private static String language(final ServerPlayer player) {
		//? if >=1.20.2 {
		return player.clientInformation().language();
		//?} else
		/*return null;*/
	}
}
