package io.github.tsiw.bulkmine.client;

import io.github.tsiw.bulkmine.BulkMine;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;

/**
 * The toggle key. Pressing it asks the server; it never flips state locally.
 * Each loader registers it with the game its own way.
 *
 * <p>Made without naming the input type: 26.3 renamed it from KEYSYM to
 * KEYBOARD, and a jar that names either fails to start on the other.
 * The key is looked up by name for the same reason: 26.3 also renumbered
 * the keys (V went from 86 to 25), and a number fixed at build time would
 * land on another key.
 */
public final class ClientKeys {
	private ClientKeys() {
	}

	private static final int DEFAULT_KEY = InputConstants.getKey("key.keyboard.v").getValue();

	//? if >=1.21.9 {
	//? if neoforge {
	/*// Registered with the game by NeoForge's key event instead.
	private static final KeyMapping.Category CATEGORY = new KeyMapping.Category(BulkMine.id("keys"));
	*///?} else {
	private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(BulkMine.id("keys"));
	//?}

	public static final KeyMapping TOGGLE =
			new KeyMapping("key.bulkmine.toggle", DEFAULT_KEY, CATEGORY);
	//?} else {
	/*public static final KeyMapping TOGGLE =
			new KeyMapping("key.bulkmine.toggle", DEFAULT_KEY, "key.category.bulkmine.keys");
	*///?}
}
