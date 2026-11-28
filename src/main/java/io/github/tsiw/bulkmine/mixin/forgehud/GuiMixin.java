package io.github.tsiw.bulkmine.mixin.forgehud;

import io.github.tsiw.bulkmine.client.BulkMineHud;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The HUD line on Forge 1.21, 1.21.6 and 1.21.7, which have no event for
 * drawing on the HUD: Forge took its overlay API out while the game's GUI
 * rendering was rewritten (and before its 1.21.1 replacement). Only those
 * builds compile this class or list it in bulkmine.mixins.json.
 */
@Mixin(Gui.class)
public abstract class GuiMixin {
	@Inject(method = "render", at = @At("TAIL"))
	private void bulkmine$render(final GuiGraphics graphics, final DeltaTracker deltaTracker, final CallbackInfo ci) {
		BulkMineHud.render(graphics);
	}
}
