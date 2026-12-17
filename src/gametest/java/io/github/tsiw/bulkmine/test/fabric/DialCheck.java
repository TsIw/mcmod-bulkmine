package io.github.tsiw.bulkmine.test.fabric;

import io.github.tsiw.bulkmine.Role;
import io.github.tsiw.bulkmine.client.BulkMineClient;
import io.github.tsiw.bulkmine.client.ClientState;
import io.github.tsiw.bulkmine.client.DialScreen;
import io.github.tsiw.bulkmine.command.BulkMineCommand;
import io.github.tsiw.bulkmine.config.BulkMineConfig;
import io.github.tsiw.bulkmine.config.ConfigManager;
import io.github.tsiw.bulkmine.state.PlayerSettings;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import java.util.EnumSet;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/**
 * The dial, driven the way a player drives it: V held down, the mouse moved
 * and clicked, V let go. Takes the pictures the dial is reviewed by.
 */
final class DialCheck {
	private DialCheck() {
	}

	private static final int LEFT = 0;
	private static final int RIGHT = 1;

	static void run(final ClientGameTestContext context, final TestServerContext server) {
		context.getInput().resizeWindow(1280, 720);
		// Pictured in Japanese, the language the dial was designed in.
		language(context, "ja_jp");
		server.runOnServer(s -> {
			BulkMineCommand.setBlockTools(Blocks.OAK_PLANKS, EnumSet.noneOf(Role.class));
			player(s).setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.OAK_PLANKS));
			PlayerSettings.setCubeBelow(player(s), false);
			PlayerSettings.setTreeBelow(player(s), false);
		});
		context.waitTicks(10);
		check(context.computeOnClient(minecraft -> ClientState.dialSupported()), "the client does not see the dial channel");

		// A short press still only cycles the size.
		context.getInput().pressKey(InputConstants.KEY_V);
		context.waitFor(minecraft -> ClientState.isEnabled(), 100);
		check(context.computeOnClient(minecraft -> !(BulkMineClient.currentScreen(minecraft) instanceof DialScreen)),
				"a short press opened the dial");

		// Held: the dial opens. Pointing at "dig below" and letting go turns it on.
		openDial(context);
		point(context, DialScreen.Item.BELOW);
		context.waitTicks(5);
		check(focused(context) == DialScreen.Item.BELOW.ordinal(), "pointing did not focus dig below: "
				+ focused(context) + context.computeOnClient(minecraft -> " mouse " + minecraft.mouseHandler.xpos()
				+ "," + minecraft.mouseHandler.ypos() + " window " + minecraft.getWindow().getScreenWidth() + "x"
				+ minecraft.getWindow().getScreenHeight() + " gui " + minecraft.getWindow().getGuiScaledWidth() + "x"
				+ minecraft.getWindow().getGuiScaledHeight() + " screen " + BulkMineClient.currentScreen(minecraft)));
		context.getInput().releaseKey(InputConstants.KEY_V);
		context.waitFor(minecraft -> BulkMineClient.currentScreen(minecraft) == null, 100);
		context.waitTicks(10);
		check(server.computeOnServer(s -> PlayerSettings.cubeBelow(player(s)) && PlayerSettings.treeBelow(player(s))),
				"letting go over dig below did not turn it on");

		// A right click closes it with nothing changed.
		openDial(context);
		point(context, DialScreen.Item.BELOW);
		context.waitTicks(3);
		context.getInput().pressMouse(RIGHT);
		context.waitFor(minecraft -> BulkMineClient.currentScreen(minecraft) == null, 100);
		context.getInput().releaseKey(InputConstants.KEY_V);
		context.waitTicks(10);
		check(server.computeOnServer(s -> PlayerSettings.cubeBelow(player(s))), "a right click still changed dig below");

		// A click applies at once and leaves the dial open: clicked twice, dig
		// below goes off and on again, and letting go over it changes nothing more.
		openDial(context);
		point(context, DialScreen.Item.BELOW);
		context.waitTicks(3);
		context.getInput().pressMouse(LEFT);
		context.waitTicks(10);
		check(!server.computeOnServer(s -> PlayerSettings.cubeBelow(player(s))), "a click did not turn dig below off");
		check(context.computeOnClient(minecraft -> BulkMineClient.currentScreen(minecraft) instanceof DialScreen),
				"a click closed the dial");
		context.getInput().pressMouse(LEFT);
		context.waitTicks(10);
		check(server.computeOnServer(s -> PlayerSettings.cubeBelow(player(s))), "a second click did not turn dig below on");
		context.getInput().releaseKey(InputConstants.KEY_V);
		context.waitFor(minecraft -> BulkMineClient.currentScreen(minecraft) == null, 100);
		context.waitTicks(10);
		check(server.computeOnServer(s -> PlayerSettings.cubeBelow(player(s))), "letting go after clicks changed dig below again");

		// Add block: clicked, the tool list opens beside the ring with the
		// game's own choice ticked (the axe, for planks); the shovel is added.
		openDial(context);
		context.waitFor(minecraft -> ClientState.dial() != null && "minecraft:oak_planks".equals(ClientState.dial().block()), 100);
		point(context, DialScreen.Item.ADD_BLOCK);
		context.waitTicks(3);
		context.getInput().pressMouse(LEFT);
		context.waitTicks(3);
		clickTool(context, 1);
		context.waitTicks(5);
		clearToasts(context);
		context.takeScreenshot("bulkmine-dial-add-menu");
		context.getInput().releaseKey(InputConstants.KEY_V);
		context.waitFor(minecraft -> {
			BulkMineConfig.Blocks blocks = ConfigManager.get().server.blocks;
			return blocks.axe.contains("minecraft:oak_planks") && blocks.shovel.contains("minecraft:oak_planks");
		}, 100);

		// Opened again, the label under "add block" names both tools.
		openDial(context);
		point(context, DialScreen.Item.SIZE);
		context.waitFor(minecraft -> ClientState.dial() != null && ClientState.dial().effective()
				== Role.mask(EnumSet.of(Role.AXE, Role.SHOVEL)), 100);
		context.waitTicks(3);
		clearToasts(context);
		context.takeScreenshot("bulkmine-dial-add-listed");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitFor(minecraft -> BulkMineClient.currentScreen(minecraft) == null, 100);
		context.getInput().releaseKey(InputConstants.KEY_V);

		pictures(context, server);

		// The client half first: the server's save below writes it to the file too.
		context.runOnClient(minecraft -> {
			ConfigManager.get().client.sneakOnly = false;
			ConfigManager.get().client.hudVisible = true;
			ConfigManager.save();
		});
		server.runOnServer(s -> {
			BulkMineCommand.setBlockTools(Blocks.OAK_PLANKS, EnumSet.noneOf(Role.class));
			PlayerSettings.setCubeBelow(player(s), false);
			PlayerSettings.setTreeBelow(player(s), false);
			PlayerSettings.setCubeSameBlock(player(s), false);
			PlayerSettings.setTreeOtherLeaves(player(s), false);
			PlayerSettings.setEnabled(player(s), false);
		});
		language(context, "en_us");
	}

	/** Everything on, then everything off, each with nothing pointed at and with an item pointed at. */
	private static void pictures(final ClientGameTestContext context, final TestServerContext server) {
		// Listed for the pickaxe, as by default, whatever an earlier run left.
		server.runOnServer(s -> BulkMineCommand.setBlockTools(Blocks.STONE, EnumSet.of(Role.PICKAXE)));
		for (boolean on : new boolean[] {true, false}) {
			server.runOnServer(s -> {
				ServerPlayer player = player(s);
				PlayerSettings.setEnabled(player, on);
				PlayerSettings.setCubeSize(player, 3);
				PlayerSettings.setCubeBelow(player, on);
				PlayerSettings.setTreeBelow(player, on);
				PlayerSettings.setCubeSameBlock(player, on);
				PlayerSettings.setTreeOtherLeaves(player, false);
				// Stone is listed for the pickaxe; an empty hand has nothing to add.
				player.setItemSlot(EquipmentSlot.MAINHAND, on ? new ItemStack(Items.STONE) : ItemStack.EMPTY);
			});
			context.runOnClient(minecraft -> {
				ConfigManager.get().client.sneakOnly = on;
				ConfigManager.get().client.hudVisible = on;
			});
			context.waitFor(minecraft -> ClientState.isEnabled() == on, 100);
			// Until the action bar message and the held item's name fade out.
			context.waitTicks(80);

			String name = on ? "bulkmine-dial-all-on" : "bulkmine-dial-all-off";
			openDial(context);
			context.waitTicks(10);
			centre(context);
			context.waitTicks(5);
			check(focused(context) == -1, "the centre focused an item");
			clearToasts(context);
			context.takeScreenshot(name + "-no-focus");

			point(context, DialScreen.Item.SAME_KIND);
			context.waitTicks(5);
			check(focused(context) == DialScreen.Item.SAME_KIND.ordinal(), "pointing did not focus same kind only");
			context.takeScreenshot(name + "-focus");

			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitFor(minecraft -> BulkMineClient.currentScreen(minecraft) == null, 100);
			context.getInput().releaseKey(InputConstants.KEY_V);
			context.waitTicks(5);
		}
	}

	private static void centre(final ClientGameTestContext context) {
		double[] at = context.computeOnClient(minecraft -> new double[] {
			minecraft.getWindow().getScreenWidth() / 2.0, minecraft.getWindow().getScreenHeight() / 2.0});
		context.getInput().setCursorPos(at[0], at[1]);
	}

	private static void clearToasts(final ClientGameTestContext context) {
		//? if >=26.2 {
		context.runOnClient(minecraft -> minecraft.gui.toastManager().clear());
		//?} else
		/*context.runOnClient(minecraft -> minecraft.getToastManager().clear());*/
	}

	/** Switches the game's language and waits until the reload is off the screen. */
	static void language(final ClientGameTestContext context, final String code) {
		java.util.concurrent.CompletableFuture<Void> reload = context.computeOnClient(minecraft -> {
			minecraft.options.languageCode = code;
			minecraft.getLanguageManager().setSelected(code);
			return minecraft.reloadResourcePacks();
		});
		// Done reloading is not done showing: the loading screen still fades
		// out over the game, feeding the screen below it no mouse.
		//? if >=26.2 {
		context.waitFor(minecraft -> reload.isDone() && minecraft.gui.overlay() == null, 1200);
		//?} else
		/*context.waitFor(minecraft -> reload.isDone() && minecraft.getOverlay() == null, 1200);*/
		context.waitTicks(10);
	}

	private static void openDial(final ClientGameTestContext context) {
		context.getInput().holdKey(InputConstants.KEY_V);
		context.waitFor(minecraft -> BulkMineClient.currentScreen(minecraft) instanceof DialScreen, 100);
	}

	private static int focused(final ClientGameTestContext context) {
		return context.computeOnClient(minecraft ->
				BulkMineClient.currentScreen(minecraft) instanceof DialScreen dial ? dial.focusedIndex() : -2);
	}

	/** Moves the mouse onto an item of the ring. */
	private static void point(final ClientGameTestContext context, final DialScreen.Item item) {
		double[] at = context.computeOnClient(minecraft -> {
			DialScreen dial = (DialScreen) BulkMineClient.currentScreen(minecraft);
			return toWindow(minecraft, dial.itemCentre(item.ordinal()));
		});
		context.getInput().setCursorPos(at[0], at[1]);
	}

	/** Clicks a row of the tool list: 0 pickaxe, 1 shovel, 2 axe, 3 hoe, 4 shears. */
	private static void clickTool(final ClientGameTestContext context, final int row) {
		double[] at = context.computeOnClient(minecraft -> {
			DialScreen dial = (DialScreen) BulkMineClient.currentScreen(minecraft);
			return toWindow(minecraft, dial.toolRowCentre(row));
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.waitTicks(2);
		context.getInput().pressMouse(LEFT);
	}

	private static double[] toWindow(final Minecraft minecraft, final double[] gui) {
		Window window = minecraft.getWindow();
		return new double[] {
			gui[0] * window.getScreenWidth() / window.getGuiScaledWidth(),
			gui[1] * window.getScreenHeight() / window.getGuiScaledHeight()};
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().get(0);
	}

	private static void check(final boolean condition, final String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
