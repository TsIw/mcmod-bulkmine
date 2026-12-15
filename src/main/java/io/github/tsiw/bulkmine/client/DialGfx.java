package io.github.tsiw.bulkmine.client;

import net.minecraft.client.gui.Font;
//? if >=26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?} else
/*import net.minecraft.client.gui.GuiGraphics;*/
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
//? if >=1.21.6 {
import org.joml.Matrix3x2fStack;
//?} else
/*import com.mojang.blaze3d.vertex.PoseStack;*/

/**
 * The few drawing calls the dial makes, each spelled the way this game
 * version spells it, so the dial itself reads the same on every version.
 */
final class DialGfx {
	//? if >=26.1 {
	private final GuiGraphicsExtractor graphics;

	DialGfx(final GuiGraphicsExtractor graphics) {
		this.graphics = graphics;
	}
	//?} else {
	/*private final GuiGraphics graphics;

	DialGfx(final GuiGraphics graphics) {
		this.graphics = graphics;
	}
	*///?}

	void fill(final int x0, final int y0, final int x1, final int y1, final int argb) {
		graphics.fill(x0, y0, x1, y1, argb);
	}

	void text(final Font font, final Component text, final int x, final int y, final int argb) {
		//? if >=26.1 {
		graphics.text(font, text, x, y, argb, true);
		//?} else
		/*graphics.drawString(font, text, x, y, argb, true);*/
	}

	void centredText(final Font font, final Component text, final int x, final int y, final int argb) {
		text(font, text, x - font.width(text) / 2, y, argb);
	}

	void item(final ItemStack stack, final int x, final int y) {
		//? if >=26.1 {
		graphics.item(stack, x, y);
		//?} else
		/*graphics.renderItem(stack, x, y);*/
	}

	/** Moves and scales what follows, until {@link #pop}. */
	void push(final float x, final float y, final float scale) {
		//? if >=1.21.6 {
		Matrix3x2fStack pose = graphics.pose();
		pose.pushMatrix();
		pose.translate(x, y);
		pose.scale(scale, scale);
		//?} else {
		/*PoseStack pose = graphics.pose();
		pose.pushPose();
		pose.translate(x, y, 0.0F);
		pose.scale(scale, scale, 1.0F);
		*///?}
	}

	void pop() {
		//? if >=1.21.6 {
		graphics.pose().popMatrix();
		//?} else
		/*graphics.pose().popPose();*/
	}
}
