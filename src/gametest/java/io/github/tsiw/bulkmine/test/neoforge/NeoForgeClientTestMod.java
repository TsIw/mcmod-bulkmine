package io.github.tsiw.bulkmine.test.neoforge;

import io.github.tsiw.bulkmine.test.harness.ClientDriver;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Feeds client ticks to {@link ClientDriver}, the client smoke test. Development only. */
@Mod(value = "bulkmine_gametest", dist = Dist.CLIENT)
public class NeoForgeClientTestMod {
	public NeoForgeClientTestMod() {
		if (ClientDriver.enabled()) {
			NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> ClientDriver.tick());
		}
	}
}
