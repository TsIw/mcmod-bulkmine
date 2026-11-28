package io.github.tsiw.bulkmine.test.forge;

import io.github.tsiw.bulkmine.test.harness.ClientDriver;
import net.minecraftforge.event.TickEvent;

/** Feeds client ticks to {@link ClientDriver}, the client smoke test. Only touched on the client. */
final class ForgeClientTests {
	private ForgeClientTests() {
	}

	static void init() {
		if (ClientDriver.enabled()) {
			TickEvent.ClientTickEvent.Post.BUS.addListener(event -> ClientDriver.tick());
		}
	}
}
