package io.github.tsiw.bulkmine.client;

import io.github.tsiw.bulkmine.BulkMine;
import io.github.tsiw.bulkmine.net.BulkMinePayloads;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;

/**
 * The toggle key. Pressing it asks the server; it never flips state locally.
 *
 * <p>Made without naming the input type: 26.3 renamed it from KEYSYM to
 * KEYBOARD, and a jar that names either one fails to start on the other.
 * The key is looked up by name for the same reason: 26.3 also renumbered
 * the keys (V went from 86 to 25), and a number fixed at build time would
 * land on another key.
 */
public final class ClientKeys {
	private ClientKeys() {
	}

	private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(BulkMine.id("keys"));

	private static final KeyMapping TOGGLE = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.bulkmine.toggle", InputConstants.getKey("key.keyboard.v").getValue(), CATEGORY));

	public static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (TOGGLE.consumeClick()) {
				if (client.player != null && ClientState.serverSupported()) {
					ClientPlayNetworking.send(new BulkMinePayloads.ToggleRequest());
				}
			}
		});
	}
}
