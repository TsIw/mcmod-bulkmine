package io.github.tsiw.bulkmine.test.forge;

import io.github.tsiw.bulkmine.test.harness.ClientDriver;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;

/** Feeds client ticks to {@link ClientDriver}, the client smoke test. Only touched on the client. */
final class ForgeClientTests {
	private ForgeClientTests() {
	}

	static void init() {
		if (ClientDriver.enabled()) {
			//? if >=1.21.6 {
			TickEvent.ClientTickEvent.Post.BUS.addListener(event -> ClientDriver.tick());
			//?} else if >=1.20.5 {
			/*MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent.Post event) -> ClientDriver.tick());
			*///?} else {
			/*MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> {
				if (event.phase == TickEvent.Phase.END) {
					ClientDriver.tick();
				}
			});
			*///?}
		}
	}
}
