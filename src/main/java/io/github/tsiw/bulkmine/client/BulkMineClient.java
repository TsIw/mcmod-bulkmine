package io.github.tsiw.bulkmine.client;

import io.github.tsiw.bulkmine.Colours;
import io.github.tsiw.bulkmine.platform.ClientPlatform;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * The client's life cycle, shared by every loader: the keybind, the HUD line,
 * and the action bar nudge that confirms a toggle actually reached the server.
 * Each loader's client entry point forwards its events here.
 */
public final class BulkMineClient {
	private BulkMineClient() {
	}

	/** The server told us the state. */
	public static void onState(final boolean enabled, final int cubeSize) {
		ClientState.set(enabled, cubeSize);

		// The permanent HUD line answers "what is it doing right now"; this
		// answers "did my keypress land", which is a different question.
		// Same colours as the HUD line, so the two read as one thing.
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player != null) {
			Component message = enabled
					? Component.translatable("bulkmine.toggle.on", cubeSize).withStyle(style -> style.withColor(Colours.ON))
					: Component.translatable("bulkmine.toggle.off").withStyle(style -> style.withColor(Colours.OFF));
			//? if >=26.1 {
			minecraft.player.sendOverlayMessage(message);
			//?} else
			/*minecraft.player.displayClientMessage(message, true);*/
		}
	}

	public static void onDisconnect() {
		ClientState.reset();
	}

	/** Once a tick: turns presses of the toggle key into requests to the server. */
	public static void onClientTick(final Minecraft minecraft) {
		while (ClientKeys.TOGGLE.consumeClick()) {
			if (minecraft.player != null && ClientState.serverSupported()) {
				ClientPlatform.get().sendToggle();
			}
		}
	}
}
