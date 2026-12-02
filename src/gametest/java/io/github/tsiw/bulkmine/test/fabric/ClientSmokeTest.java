package io.github.tsiw.bulkmine.test.fabric;

import io.github.tsiw.bulkmine.client.BulkMineHud;
import io.github.tsiw.bulkmine.client.ClientState;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Starts the real client, opens a single-player world and presses the toggle
 * key, so the client half of the mod -- the key, the packets, the HUD line --
 * runs for real. The server game tests never load any of it, which is how a
 * client that could not start on 26.3 went unnoticed.
 */
public class ClientSmokeTest implements FabricClientGameTest {
	@Override
	public void runTest(final ClientGameTestContext context) {
		// A run for the mod page's pictures (ScreenshotTour) is not a test run.
		if (System.getProperty("bulkmine.shots") != null) {
			return;
		}
		try {
			run(context);
			report("PASS");
		} catch (RuntimeException | Error e) {
			report("FAIL " + e);
			throw e;
		}
	}

	/**
	 * Writes PASS or FAIL to the file -Dbulkmine.clienttest.result names, as
	 * ClientDriver does, so tools/testall.sh can run several clients from one
	 * Gradle call and still tell them apart.
	 */
	private static void report(final String result) {
		String path = System.getProperty("bulkmine.clienttest.result");
		if (path == null) {
			return;
		}
		try {
			java.nio.file.Files.writeString(java.nio.file.Path.of(path), result + System.lineSeparator());
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}

	private static void run(final ClientGameTestContext context) {
		// Several test clients run side by side and only one window has the
		// focus; the rest would pause their world and stall.
		context.runOnClient(minecraft -> minecraft.options.pauseOnLostFocus = false);
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			// Waited for this way rather than through the test API's level
			// context, which Fabric API renamed between 26.x versions.
			context.waitFor(minecraft -> minecraft.player != null && minecraft.level != null, 600);
			context.waitTicks(40);

			check(context.computeOnClient(minecraft -> ClientState.serverSupported()),
					"the client does not see the mod on its own single-player server");
			check(!context.computeOnClient(minecraft -> ClientState.isEnabled()), "the toggle started on");
			java.util.List<String> untranslated = context.computeOnClient(
					minecraft -> io.github.tsiw.bulkmine.test.harness.Translations.missing());
			check(untranslated.isEmpty(), "the game lacks these of the mod's messages: " + untranslated);

			// Each press is a round trip: the key asks, the server answers.
			context.getInput().pressKey(InputConstants.KEY_V);
			context.waitFor(minecraft -> ClientState.isEnabled() && ClientState.cubeSize() == 3, 100);
			// Draws the HUD line at least once, on in the corner.
			context.takeScreenshot("bulkmine-on-3");

			context.getInput().pressKey(InputConstants.KEY_V);
			context.waitFor(minecraft -> ClientState.isEnabled() && ClientState.cubeSize() == 5, 100);

			context.getInput().pressKey(InputConstants.KEY_V);
			context.waitFor(minecraft -> !ClientState.isEnabled(), 100);
			context.takeScreenshot("bulkmine-off");

			// F1 hides the HUD, and the line with it; 26.1 and 26.2 keep that
			// switch in different places.
			check(!context.computeOnClient(BulkMineHud::guiHidden), "the HUD reads as hidden before F1");
			context.getInput().pressKey(InputConstants.KEY_F1);
			context.waitFor(BulkMineHud::guiHidden, 100);
			context.getInput().pressKey(InputConstants.KEY_F1);
			context.waitFor(minecraft -> !BulkMineHud.guiHidden(minecraft), 100);

			DialCheck.run(context, world.getServer());
		}
	}

	private static void check(final boolean condition, final String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
