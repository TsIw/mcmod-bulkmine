package io.github.tsiw.bulkmine.client;

import io.github.tsiw.bulkmine.Colours;
import io.github.tsiw.bulkmine.config.ConfigManager;
import net.minecraft.client.Minecraft;
//? if >=26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?} else
/*import net.minecraft.client.gui.GuiGraphics;*/
import net.minecraft.network.chat.Component;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.function.Predicate;
import net.minecraft.client.Options;
import net.minecraft.client.gui.Gui;
//? if >=1.21.6 {
import org.joml.Matrix3x2fStack;
//?} else
/*import com.mojang.blaze3d.vertex.PoseStack;*/

/**
 * One small line of text in a corner, always on, saying what the toggle is
 * doing and at what size. Text only -- no textures, no icons. Each loader
 * calls {@link #render} from its own HUD hook.
 */
public final class BulkMineHud {
	private BulkMineHud() {
	}

	/** Small enough to stay out of the way, large enough to still read. */
	private static final float SCALE = 0.6F;
	private static final int MARGIN = 4;

	// Shared with the action bar messages that mirror this line, so the two
	// can never drift apart.
	private static final int COLOUR_ON = Colours.opaque(Colours.ON);
	private static final int COLOUR_OFF = Colours.opaque(Colours.OFF);
	private static final int COLOUR_UNSUPPORTED = Colours.opaque(Colours.ALERT);

	/**
	 * Whether F1 has hidden the HUD. 26.1 kept that in {@code Options.hideGui};
	 * 26.2 moved it to {@code Gui.hud}. A jar built for one patch release may
	 * be run on another, so it looks for whichever this game has, once,
	 * rather than naming either: a jar that names a field the game lacks
	 * fails the moment it draws.
	 */
	private static final Predicate<Minecraft> GUI_HIDDEN = findGuiHidden();

	private static Predicate<Minecraft> findGuiHidden() {
		try {
			Field hud = Gui.class.getField("hud");
			Method isHidden = hud.getType().getMethod("isHidden");
			return minecraft -> {
				try {
					return (boolean) isHidden.invoke(hud.get(minecraft.gui));
				} catch (ReflectiveOperationException e) {
					return false;
				}
			};
		} catch (NoSuchFieldException | NoSuchMethodException e) {
			// An older game: fall through to the option.
		}
		try {
			Field hideGui = Options.class.getField("hideGui");
			return minecraft -> {
				try {
					return hideGui.getBoolean(minecraft.options);
				} catch (IllegalAccessException e) {
					return false;
				}
			};
		} catch (NoSuchFieldException e) {
			return minecraft -> false;
		}
	}

	/**
	 * Whether F1 has hidden the HUD, on whichever game this is. Before 26.1 the
	 * game is obfuscated when played, so looking fields up by name would miss;
	 * those builds name the option directly, as it never moved there.
	 */
	public static boolean guiHidden(final Minecraft minecraft) {
		//? if >=26.1 {
		return GUI_HIDDEN.test(minecraft);
		//?} else {
		/*return minecraft.options.hideGui;
		*///?}
	}

	/** Frames that drew the line; the client tests read it. */
	private static int drawn;

	public static int timesDrawn() {
		return drawn;
	}

	//? if >=26.1 {
	public static void render(final GuiGraphicsExtractor graphics) {
	//?} else
	/*public static void render(final GuiGraphics graphics) {*/
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null) {
			return;
		}
		// F1 and the F3 debug screen both mean "get out of the way".
		//? if >=1.20.2 {
		boolean debugScreen = minecraft.getDebugOverlay().showDebugScreen();
		//?} else
		/*boolean debugScreen = minecraft.options.renderDebug;*/
		if (guiHidden(minecraft) || debugScreen || !ConfigManager.get().client.hudVisible) {
			return;
		}

		Component text;
		int colour;
		if (!ClientState.serverSupported()) {
			text = Component.translatable("bulkmine.hud.unsupported");
			colour = COLOUR_UNSUPPORTED;
		} else if (ClientState.isEnabled()) {
			text = Component.translatable("bulkmine.hud.on", ClientState.cubeSize());
			colour = COLOUR_ON;
		} else {
			text = Component.translatable("bulkmine.hud.off");
			colour = COLOUR_OFF;
		}

		// Lay the corner out in real screen pixels, then divide by the scale,
		// because the scaled matrix multiplies whatever coordinates we pass.
		float width = minecraft.font.width(text) * SCALE;
		float height = minecraft.font.lineHeight * SCALE;
		String corner = ConfigManager.get().client.hudCorner;

		float x = switch (corner) {
			case "TOP_LEFT", "BOTTOM_LEFT" -> MARGIN;
			default -> graphics.guiWidth() - MARGIN - width;
		};
		float y = switch (corner) {
			case "TOP_LEFT", "TOP_RIGHT" -> MARGIN;
			default -> graphics.guiHeight() - MARGIN - height;
		};

		// A 2D matrix from 1.21.6; the 3D pose stack before.
		//? if >=1.21.6 {
		Matrix3x2fStack pose = graphics.pose();
		pose.pushMatrix();
		pose.scale(SCALE, SCALE);
		//?} else {
		/*PoseStack pose = graphics.pose();
		pose.pushPose();
		pose.scale(SCALE, SCALE, 1.0F);
		*///?}
		//? if >=26.1 {
		graphics.text(minecraft.font, text, Math.round(x / SCALE), Math.round(y / SCALE), colour, true);
		//?} else
		/*graphics.drawString(minecraft.font, text, Math.round(x / SCALE), Math.round(y / SCALE), colour, true);*/
		//? if >=1.21.6 {
		pose.popMatrix();
		//?} else
		/*pose.popPose();*/
		drawn++;
	}
}
