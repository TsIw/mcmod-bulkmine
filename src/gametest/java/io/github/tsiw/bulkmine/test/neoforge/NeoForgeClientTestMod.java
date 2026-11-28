package io.github.tsiw.bulkmine.test.neoforge;

import io.github.tsiw.bulkmine.test.harness.ClientDriver;
import net.neoforged.neoforge.common.NeoForge;
//? if >=1.20.5 {
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
//?} else
/*import net.neoforged.neoforge.event.TickEvent;*/

/**
 * Feeds client ticks to {@link ClientDriver}, the client smoke test. A
 * client-only mod class from 1.20.5; started by NeoForgeTestMod before.
 * Development only.
 */
//? if >=1.20.5 {
@Mod(value = "bulkmine_gametest", dist = Dist.CLIENT)
//?}
public class NeoForgeClientTestMod {
	//? if >=1.20.5 {
	public NeoForgeClientTestMod() {
		init();
	}
	//?}

	static void init() {
		if (!ClientDriver.enabled()) {
			return;
		}
		//? if >=1.20.5 {
		NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> ClientDriver.tick());
		//?} else {
		/*NeoForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> {
			if (event.phase == TickEvent.Phase.END) {
				ClientDriver.tick();
			}
		});
		*///?}
	}
}
