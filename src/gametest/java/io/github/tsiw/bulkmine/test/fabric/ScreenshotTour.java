package io.github.tsiw.bulkmine.test.fabric;

import io.github.tsiw.bulkmine.client.ClientState;
import io.github.tsiw.bulkmine.state.PlayerSettings;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

/**
 * Takes the pictures for the mod's page, not a test: started only with
 * {@code gradlew runClientGametest -PclientShots} (26.2 Fabric), which sets
 * -Dbulkmine.shots to the folder they go in. tools/ComposeShots.java then
 * turns them into the page's images and animations.
 *
 * <p>The game only moves on while the test waits, so a picture every couple of
 * ticks makes an even-paced animation however long each picture takes.
 * Every swing is a real one: the player holds the attack button on the block
 * until it breaks, and BulkMine does the rest.
 */
public class ScreenshotTour implements FabricClientGameTest {
	/** Ticks between the frames of an animation: ten frames a second. */
	private static final int FRAME_TICKS = 2;

	private ClientGameTestContext context;
	private TestServerContext server;
	private Path folder;
	private final List<String> notes = new ArrayList<>();

	@Override
	public void runTest(final ClientGameTestContext context) {
		String target = System.getProperty("bulkmine.shots");
		if (target == null) {
			return;
		}
		this.context = context;
		this.folder = Path.of(target);
		try {
			Files.createDirectories(folder);
			run();
			note("DONE");
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		} catch (RuntimeException | Error e) {
			note("FAIL " + e);
			throw e;
		} finally {
			try {
				Files.write(folder.resolve("tour.txt"), notes);
			} catch (IOException e) {
				// The pictures matter more than the notes.
			}
		}
	}

	private void note(final String line) {
		notes.add(line);
	}

	private void run() {
		String[] size = System.getProperty("bulkmine.shots.size", "1920x1080").split("x");
		context.runOnClient(minecraft -> minecraft.options.pauseOnLostFocus = false);
		context.getInput().resizeWindow(Integer.parseInt(size[0]), Integer.parseInt(size[1]));

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			server = world.getServer();
			context.waitFor(minecraft -> minecraft.player != null && minecraft.level != null, 600);
			command("gamemode survival @a");
			command("difficulty peaceful");
			command("time set 6000");
			command("weather clear");
			// Far enough to fell a whole tree from where it fits in the picture.
			command("attribute @p minecraft:block_interaction_range base set 12");
			BlockPos home = server.computeOnServer(s -> player(s).blockPosition());
			context.waitTicks(60);

			toggle(home);
			stone(home.offset(0, 0, -40));
			dirt(home.offset(30, 0, -40));
			tree(home.offset(60, 0, -40));
			durability(home.offset(90, 0, -40));
			blockCommand(home.offset(120, 0, -40));
		}
	}

	// ---------------------------------------------------------------- scenes

	/** The corner line off, then each press of V: on at 3, on at 5, off. */
	private void toggle(final BlockPos home) {
		// Empty handed: a held tool reaches into the corner the line is in.
		cliff(home, "stone", "grass_block");
		ores(home);
		hold(Items.AIR, 0);
		stand(home.offset(0, 0, 2), home.offset(0, 1, -4));
		shot("hud-off");

		String[] labels = {"on-3", "on-5", "off-again"};
		int frame = 0;
		frame = frames("toggle", frame, 10);
		for (String label : labels) {
			context.getInput().pressKey(InputConstants.KEY_V);
			frame = frames("toggle", frame, 2);
			if (label.equals("on-3")) {
				shot("hud-on-3");
			}
			frame = frames("toggle", frame, 18);
		}
		check(!context.computeOnClient(minecraft -> ClientState.isEnabled()), "the toggle did not come back off");

		// On at 3 for the swings that follow, and the message gone again.
		context.getInput().pressKey(InputConstants.KEY_V);
		context.waitFor(minecraft -> ClientState.isEnabled() && ClientState.cubeSize() == 3, 100);
		context.waitTicks(80);
	}

	/** A stone cliff, hit at the feet: a 3 wide, 2 high, 2 deep hole. */
	private void stone(final BlockPos at) {
		cliff(at, "stone", "grass_block");
		ores(at);
		swing("stone", at.offset(0, 0, 4), at.offset(0, 0, -4), Items.DIAMOND_PICKAXE);
	}

	private void dirt(final BlockPos at) {
		cliff(at, "dirt", "grass_block");
		swing("dirt", at.offset(0, 0, 4), at.offset(0, 0, -4), Items.DIAMOND_SHOVEL);
	}

	/** A grown oak, felled from the bottom log: every log and leaf goes. */
	private void tree(final BlockPos at) {
		clearArea(at);
		BlockPos base = at.offset(0, 0, -9);
		command("place feature minecraft:oak " + base.getX() + " " + base.getY() + " " + base.getZ());
		context.waitTicks(10);
		String before = treeCount(base);
		// A wider view than usual, so the crown fits above the cut.
		int fov = context.computeOnClient(minecraft -> minecraft.options.fov().get());
		context.runOnClient(minecraft -> minecraft.options.fov().set(90));
		try {
			swing("tree", at, base, Items.DIAMOND_AXE);
		} finally {
			context.runOnClient(minecraft -> minecraft.options.fov().set(fov));
		}
		String after = treeCount(base);
		note("tree: before " + before + ", after " + after);
		check(after.equals("0 logs, 0 leaves"), "the tree was not all felled: " + after);
	}

	/** A pickaxe on its last two points of durability meets a stone wall. */
	private void durability(final BlockPos at) {
		cliff(at, "stone", "grass_block");
		BlockPos target = at.offset(0, 0, -4);
		hold(Items.DIAMOND_PICKAXE, 2);
		stand(at, target);
		context.waitTicks(20);
		int frame = frames("durability", 0, 6);
		frame = mine("durability", frame, target);
		frames("durability", frame, 4);
		shot("durability-warning");
		frames("durability", frame + 4, 26);
	}

	/** Adding a block from the chat, and what the command answers. */
	private void blockCommand(final BlockPos at) {
		clearArea(at);
		// A block the default lists leave out; removed first so the add is
		// news however often the tour runs.
		command("bulkmine block remove minecraft:cyan_terracotta");
		hold(Items.DIAMOND_PICKAXE, 0);
		stand(at, at.offset(0, 0, -8));
		context.waitTicks(20);

		context.getInput().pressKey(options -> options.keyChat);
		context.waitTicks(5);
		context.getInput().typeChars("/bulkmine block add minecraft:cyan_terracotta pickaxe");
		context.waitTicks(5);
		shot("command-typed");
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(10);
		shot("command-result");
		context.getInput().pressKey(options -> options.keyChat);
		context.waitTicks(5);
		shot("command-result-chat");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(5);
	}

	// ------------------------------------------------------------- pieces

	/**
	 * Stands back from the target, holds the attack button until it breaks,
	 * and films it all: the frames are swing-NN, the stills swing-before and
	 * swing-after once the drops have landed.
	 */
	private void swing(final String name, final BlockPos stand, final BlockPos target, final Item tool) {
		hold(tool, 0);
		stand(stand, target);
		context.waitTicks(20);
		shot(name + "-before");
		int frame = frames(name, 0, 6);
		frame = mine(name, frame, target);
		frame = frames(name, frame, 30);
		shot(name + "-after");
	}

	/** Holds the attack button on the target until it is gone, a frame at a time. */
	private int mine(final String name, final int first, final BlockPos target) {
		context.getInput().lookAt(target);
		int frame = first;
		context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		try {
			for (int i = 0; i < 60 && !isAir(target); i++) {
				frame = frames(name, frame, 1);
			}
		} finally {
			context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		}
		check(isAir(target), name + ": the block at " + target.toShortString() + " never broke");
		return frame;
	}

	/** A run of animation frames, FRAME_TICKS apart. */
	private int frames(final String name, final int first, final int count) {
		for (int i = 0; i < count; i++) {
			context.waitTicks(FRAME_TICKS);
			context.takeScreenshot(TestScreenshotOptions.of(String.format("%s-%03d", name, first + i))
					.withDestinationDir(folder.resolve("frames")).disableCounterPrefix());
		}
		return first + count;
	}

	private void shot(final String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).withDestinationDir(folder).disableCounterPrefix());
	}

	/** Puts the player at {@code feet}, facing the target, with the item drops of earlier scenes gone. */
	private void stand(final BlockPos feet, final BlockPos target) {
		command("kill @e[type=minecraft:item]");
		command(String.format("tp @a %d.5 %d %d.5", feet.getX(), feet.getY(), feet.getZ()));
		context.waitTicks(40);
		context.getInput().lookAt(target);
		context.waitTicks(5);
	}

	/**
	 * A wall of {@code body} topped with {@code top}, eleven wide and four high,
	 * its face four blocks in front of {@code at}, with clear ground before it.
	 * Low enough that the sky shows above it from where the player stands.
	 */
	private void cliff(final BlockPos at, final String body, final String top) {
		clearArea(at);
		command(fill(at.offset(-5, 0, -4), at.offset(5, 2, -9), body));
		command(fill(at.offset(-5, 3, -4), at.offset(5, 3, -9), top));
	}

	/** A few ores in the face of a stone cliff, clear of the hole a swing digs. */
	private void ores(final BlockPos at) {
		command(fill(at.offset(-3, 1, -4), at.offset(-3, 1, -4), "coal_ore"));
		command(fill(at.offset(-4, 0, -4), at.offset(-4, 0, -4), "coal_ore"));
		command(fill(at.offset(3, 2, -4), at.offset(3, 2, -4), "iron_ore"));
	}

	/** Air above the ground around a scene, and grass under it. */
	private void clearArea(final BlockPos at) {
		command(fill(at.offset(-12, 0, -14), at.offset(12, 15, 4), "air"));
		command(fill(at.offset(-12, -1, -14), at.offset(12, -1, 4), "grass_block"));
	}

	private static String fill(final BlockPos from, final BlockPos to, final String block) {
		return String.format("fill %d %d %d %d %d %d minecraft:%s",
				from.getX(), from.getY(), from.getZ(), to.getX(), to.getY(), to.getZ(), block);
	}

	/** Puts a tool in the player's hand, with this much durability left (0: new). */
	private void hold(final Item item, final int durabilityLeft) {
		server.runOnServer(s -> {
			ItemStack stack = new ItemStack(item);
			if (durabilityLeft > 0) {
				stack.setDamageValue(stack.getMaxDamage() - durabilityLeft);
			}
			player(s).setItemSlot(EquipmentSlot.MAINHAND, stack);
		});
		context.waitTicks(5);
	}

	/** How many of the oak's logs and leaves stand around its base. */
	private String treeCount(final BlockPos base) {
		return server.computeOnServer(s -> {
			int logs = 0;
			int leaves = 0;
			for (BlockPos pos : BlockPos.betweenClosed(base.offset(-6, 0, -6), base.offset(6, 14, 6))) {
				var state = s.overworld().getBlockState(pos);
				if (state.is(net.minecraft.world.level.block.Blocks.OAK_LOG)) {
					logs++;
				} else if (state.is(net.minecraft.world.level.block.Blocks.OAK_LEAVES)) {
					leaves++;
				}
			}
			return logs + " logs, " + leaves + " leaves";
		});
	}

	private boolean isAir(final BlockPos pos) {
		return server.computeOnServer(s -> s.overworld().getBlockState(pos).isAir());
	}

	private void command(final String command) {
		server.runCommand(command);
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
