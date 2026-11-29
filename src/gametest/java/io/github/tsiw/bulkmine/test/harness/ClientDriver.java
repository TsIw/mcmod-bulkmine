package io.github.tsiw.bulkmine.test.harness;

import io.github.tsiw.bulkmine.client.BulkMineHud;
import io.github.tsiw.bulkmine.client.ClientKeys;
import io.github.tsiw.bulkmine.client.ClientState;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
//? if >=1.21.9 {
import net.minecraft.client.input.KeyEvent;
//?}

/**
 * The client smoke test for the loaders with no client test API of their
 * own (NeoForge and Forge; Fabric has ClientSmokeTest). The same checks:
 * open a fresh single-player world, press V for ON(3), ON(5) and OFF, see
 * the HUD line drawn, and see F1 hide it.
 *
 * <p>Each loader calls {@link #tick} at the end of every client tick when
 * the game was started with {@code -Dbulkmine.clienttest=<report file>}.
 * The driver writes PASS or FAIL and the reason to that file, then quits the
 * game, so a script can tell the two apart without reading the log.
 *
 * <p>Keys go through the game's own keyboard handler, the way a real key
 * press arrives, not through the key mapping: a default key that lands on
 * the wrong number (as V did on 26.3) shows up here.
 */
public final class ClientDriver {
	private ClientDriver() {
	}

	private static final String PROPERTY = "bulkmine.clienttest";
	/** Long enough to make a world on a slow machine; a hang fails instead. */
	private static final int TIMEOUT_TICKS = 20 * 60 * 5;
	/** A round trip to the server, with room for a machine busy with other clients. */
	private static final int STEP_TICKS = 200;

	private record Step(String what, BooleanSupplier until, Runnable action) {
	}

	private static List<Step> steps;
	private static int index;
	private static int waited;
	private static int total;
	private static int drawnBefore;
	private static boolean done;

	/** Whether this run is the client smoke test. */
	public static boolean enabled() {
		return System.getProperty(PROPERTY) != null;
	}

	public static void tick() {
		if (done || !enabled()) {
			return;
		}
		Minecraft minecraft = Minecraft.getInstance();
		if (steps == null) {
			steps = plan(minecraft);
			// Several test clients run side by side and only one window has
			// the focus; the rest would pause their world and stall.
			minecraft.options.pauseOnLostFocus = false;
		}
		try {
			// A stray Escape (or a click outside the window) opens the pause
			// menu, which stops a single-player world. Close it and go on.
			if (index >= 3 && screen(minecraft) instanceof PauseScreen) {
				setScreen(minecraft, null);
			}
			if (++total > TIMEOUT_TICKS) {
				throw new AssertionError("gave up after " + TIMEOUT_TICKS + " ticks, on screen " + screenName(minecraft));
			}
			Step step = steps.get(index);
			if (!step.until().getAsBoolean()) {
				if (++waited > (index < 3 ? TIMEOUT_TICKS : STEP_TICKS)) {
					throw new AssertionError("timed out: " + step.what() + ", on screen " + screenName(minecraft));
				}
				return;
			}
			waited = 0;
			if (step.action() != null) {
				step.action().run();
			}
			if (++index == steps.size()) {
				finish(minecraft, "PASS");
			}
		} catch (Throwable e) {
			finish(minecraft, "FAIL " + e);
		}
	}

	private static List<Step> plan(final Minecraft minecraft) {
		List<Step> plan = new ArrayList<>();
		// Whatever screen the game opens on -- the title screen, or on a first
		// run the accessibility welcome -- once it has finished loading.
		plan.add(new Step("the game to finish loading", () -> loaded(minecraft) && screen(minecraft) != null,
				() -> openCreateWorld(minecraft)));
		plan.add(new Step("the create world screen", () -> screen(minecraft) instanceof CreateWorldScreen,
				() -> create((CreateWorldScreen) screen(minecraft))));
		plan.add(new Step("the world to load", () -> {
			// Forge marks its settings experimental, and the game asks first.
			if (screen(minecraft) instanceof ConfirmScreen confirm) {
				confirm(confirm);
				return false;
			}
			return minecraft.player != null && minecraft.level != null && screen(minecraft) == null;
		}, null));
		plan.add(new Step("a moment in the world", ticks(40), () -> {
			check(ClientState.serverSupported(), "the client does not see the mod on its own single-player server");
			check(!ClientState.isEnabled(), "the toggle started on");
			// A pack.mcmeta the game rejects drops the mod's assets silently,
			// leaving the HUD to show raw keys.
			List<String> untranslated = Translations.missing();
			check(untranslated.isEmpty(), "the game lacks these of the mod's messages: " + untranslated);
			check("key.keyboard.v".equals(ClientKeys.TOGGLE.getDefaultKey().getName()),
					"the toggle's default key is " + ClientKeys.TOGGLE.getDefaultKey().getName());
			drawnBefore = BulkMineHud.timesDrawn();
			press(minecraft, InputConstants.KEY_V);
		}));
		plan.add(new Step("ON(3)", () -> ClientState.isEnabled() && ClientState.cubeSize() == 3,
				() -> press(minecraft, InputConstants.KEY_V)));
		plan.add(new Step("ON(5)", () -> ClientState.isEnabled() && ClientState.cubeSize() == 5,
				() -> press(minecraft, InputConstants.KEY_V)));
		plan.add(new Step("OFF", () -> !ClientState.isEnabled(), () -> {
			check(BulkMineHud.timesDrawn() > drawnBefore, "the HUD line was never drawn");
			check(!BulkMineHud.guiHidden(minecraft), "the HUD reads as hidden before F1");
			press(minecraft, InputConstants.KEY_F1);
		}));
		plan.add(new Step("F1 to hide the HUD", () -> BulkMineHud.guiHidden(minecraft), () -> {
			drawnBefore = BulkMineHud.timesDrawn();
		}));
		plan.add(new Step("a moment hidden", ticks(10), () -> {
			check(BulkMineHud.timesDrawn() == drawnBefore, "the HUD line was drawn while F1 hid the HUD");
			press(minecraft, InputConstants.KEY_F1);
		}));
		plan.add(new Step("F1 to show the HUD again", () -> !BulkMineHud.guiHidden(minecraft), null));
		return plan;
	}

	/** True once that many more ticks have passed since it was first asked. */
	private static BooleanSupplier ticks(final int count) {
		int[] left = {count};
		return () -> --left[0] <= 0;
	}

	private static boolean loaded(final Minecraft minecraft) {
		//? if >=26.2 {
		return minecraft.gui.overlay() == null;
		//?} else {
		/*return minecraft.getOverlay() == null;
		*///?}
	}

	/** For failures: a warning screen left open is the usual reason a run stalls. */
	private static String screenName(final Minecraft minecraft) {
		Screen screen = screen(minecraft);
		return screen == null ? "none" : screen.getClass().getName();
	}

	private static Screen screen(final Minecraft minecraft) {
		//? if >=26.2 {
		return minecraft.gui.screen();
		//?} else {
		/*return minecraft.screen;
		*///?}
	}

	private static void setScreen(final Minecraft minecraft, final Screen screen) {
		//? if >=26.2 {
		minecraft.gui.setScreen(screen);
		//?} else {
		/*minecraft.setScreen(screen);
		*///?}
	}

	/** Answers Yes. */
	private static void confirm(final ConfirmScreen screen) {
		try {
			Field callback = ConfirmScreen.class.getDeclaredField("callback");
			callback.setAccessible(true);
			((BooleanConsumer) callback.get(screen)).accept(true);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("could not answer " + screen.getTitle().getString(), e);
		}
	}

	/** What the screen's Create button does. */
	private static void create(final CreateWorldScreen screen) {
		try {
			Method onCreate = CreateWorldScreen.class.getDeclaredMethod("onCreate");
			onCreate.setAccessible(true);
			onCreate.invoke(screen);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("could not press Create", e);
		}
	}

	private static void openCreateWorld(final Minecraft minecraft) {
		//? if >=1.21.9 {
		CreateWorldScreen.openFresh(minecraft, () -> setScreen(minecraft, new TitleScreen()));
		//?} else {
		/*CreateWorldScreen.openFresh(minecraft, new TitleScreen());
		*///?}
	}

	/** A press and a release, through the game's keyboard handler. */
	private static void press(final Minecraft minecraft, final int key) {
		//? if <1.21.9 {
		/*long window = minecraft.getWindow().getWindow();
		minecraft.keyboardHandler.keyPress(window, key, 0, 1, 0);
		minecraft.keyboardHandler.keyPress(window, key, 0, 0, 0);
		*///?} else {
		try {
			Method keyPress = KeyboardHandler.class.getDeclaredMethod("keyPress", long.class, int.class, KeyEvent.class);
			keyPress.setAccessible(true);
			long window = minecraft.getWindow().handle();
			KeyEvent event = new KeyEvent(key, 0, 0);
			keyPress.invoke(minecraft.keyboardHandler, window, 1, event);
			keyPress.invoke(minecraft.keyboardHandler, window, 0, event);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("could not press key " + key, e);
		}
		//?}
	}

	private static void check(final boolean condition, final String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}

	private static void finish(final Minecraft minecraft, final String result) {
		done = true;
		String line = result + (result.equals("PASS") ? "" : " (at step " + (index + 1) + ": "
				+ (steps == null || index >= steps.size() ? "?" : steps.get(index).what()) + ")");
		try {
			Files.writeString(Path.of(System.getProperty(PROPERTY)), line + "\n", StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new RuntimeException(e);
		}
		minecraft.stop();
	}
}
