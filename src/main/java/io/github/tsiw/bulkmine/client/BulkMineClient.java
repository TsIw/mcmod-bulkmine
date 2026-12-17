package io.github.tsiw.bulkmine.client;

import io.github.tsiw.bulkmine.Colours;
import io.github.tsiw.bulkmine.config.ConfigManager;
import io.github.tsiw.bulkmine.net.BulkMinePayloads;
import io.github.tsiw.bulkmine.platform.ClientPlatform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * The client's life cycle, shared by every loader: the keybind, the HUD line,
 * and the action bar nudge that confirms a toggle actually reached the server.
 * Each loader's client entry point forwards its events here.
 */
public final class BulkMineClient {
	private BulkMineClient() {
	}

	/** Set when the size was changed from the dial, which shows it already. */
	private static boolean quietState;

	static void quietNextState() {
		quietState = true;
	}

	/** The server told us the state. */
	public static void onState(final boolean enabled, final int cubeSize) {
		ClientState.set(enabled, cubeSize);
		if (quietState) {
			quietState = false;
			return;
		}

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
		quietState = false;
		pressedAt = -1;
		toldSneakOnly = false;
	}

	/** The server answered the dial: remember it, and let an open dial redraw. */
	public static void onDialState(final BulkMinePayloads.DialState state) {
		ClientState.setDial(state);
	}

	/** How long V must be held to open the dial instead of cycling the size. */
	public static final long LONG_PRESS_NANOS = 250_000_000L;

	/** When V went down, or -1 while it is up. */
	private static long pressedAt = -1;
	/** Whether this connection's server has heard the sneaking-only choice. */
	private static boolean toldSneakOnly;

	/**
	 * Once a tick. A short press of V cycles the size, as it always has, but
	 * now as V is let go rather than as it goes down: until then it might
	 * still become a long press, which opens the dial. A server without the
	 * dial keeps the old behaviour exactly, sending on the press.
	 */
	public static void onClientTick(final Minecraft minecraft) {
		if (minecraft.player != null && !toldSneakOnly && ClientState.dialSupported()) {
			// Our version first, so the server can say when it runs a newer one.
			ClientPlatform.get().sendDial(new BulkMinePayloads.DialRequest(BulkMinePayloads.DialRequest.ACTION_HELLO,
					io.github.tsiw.bulkmine.VersionCheck.encode(io.github.tsiw.bulkmine.VersionCheck.modVersion()), ""));
			ClientPlatform.get().sendDial(new BulkMinePayloads.DialRequest(
					BulkMinePayloads.DialRequest.ACTION_SNEAK_ONLY,
					ConfigManager.get().client.sneakOnly ? 1 : 0, ""));
			toldSneakOnly = true;
		}

		boolean dial = minecraft.player != null && ClientState.dialSupported()
				&& ClientInput.keyboardKey(ClientKeys.TOGGLE) >= 0;
		while (ClientKeys.TOGGLE.consumeClick()) {
			if (minecraft.player == null || !ClientState.serverSupported()) {
				continue;
			}
			if (!dial) {
				ClientPlatform.get().sendToggle();
			} else if (pressedAt < 0) {
				pressedAt = System.nanoTime();
			}
		}
		if (pressedAt < 0) {
			return;
		}
		if (!dial || currentScreen(minecraft) != null) {
			// Something else took over (a chat box, a lost connection): drop it.
			pressedAt = -1;
			return;
		}
		if (!ClientKeys.TOGGLE.isDown()) {
			pressedAt = -1;
			ClientPlatform.get().sendToggle();
		} else if (System.nanoTime() - pressedAt >= LONG_PRESS_NANOS) {
			pressedAt = -1;
			openDial(minecraft);
		}
	}

	/** Opens the dial and asks the server where the held block stands. */
	public static void openDial(final Minecraft minecraft) {
		String block = DialScreen.heldBlockId(minecraft);
		ClientPlatform.get().sendDial(new BulkMinePayloads.DialRequest(
				BulkMinePayloads.DialRequest.ACTION_QUERY, 0, block));
		showScreen(minecraft, new DialScreen(block));
	}

	/** The open screen, if any. 26.2 moved it from the game onto its GUI. */
	public static Screen currentScreen(final Minecraft minecraft) {
		//? if >=26.2 {
		return minecraft.gui.screen();
		//?} else
		/*return minecraft.screen;*/
	}

	public static void showScreen(final Minecraft minecraft, final Screen screen) {
		//? if >=26.2 {
		minecraft.gui.setScreen(screen);
		//?} else
		/*minecraft.setScreen(screen);*/
	}

}
