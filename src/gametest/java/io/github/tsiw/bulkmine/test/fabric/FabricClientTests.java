package io.github.tsiw.bulkmine.test.fabric;

import io.github.tsiw.bulkmine.test.harness.ClientDriver;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

/**
 * Feeds client ticks to {@link ClientDriver}, the client smoke test, on Fabric
 * versions older than Fabric's own client test API (before 1.21.4), which
 * {@link ClientSmokeTest} uses from there on. Development only.
 */
public class FabricClientTests implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		if (ClientDriver.enabled()) {
			ClientTickEvents.END_CLIENT_TICK.register(minecraft -> ClientDriver.tick());
		}
	}
}
