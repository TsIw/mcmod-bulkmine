package io.github.tsiw.bulkmine.platform.neoforge;

import io.github.tsiw.bulkmine.BulkMine;
import io.github.tsiw.bulkmine.client.BulkMineClient;
import io.github.tsiw.bulkmine.client.BulkMineHud;
import io.github.tsiw.bulkmine.client.ClientKeys;
import io.github.tsiw.bulkmine.net.BulkMinePayloads;
import io.github.tsiw.bulkmine.platform.ClientPlatform;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.NeoForge;

/** NeoForge's way into {@link BulkMineClient}. Loaded on the client only. */
@Mod(value = BulkMine.MOD_ID, dist = Dist.CLIENT)
public class NeoForgeClientEntrypoint {
	public NeoForgeClientEntrypoint(final IEventBus modBus) {
		ClientPlatform.install(new ClientPlatform() {
			@Override
			public boolean canSendToggle() {
				return Minecraft.getInstance().getConnection() != null
						&& Minecraft.getInstance().getConnection().hasChannel(BulkMinePayloads.ToggleRequest.TYPE);
			}

			@Override
			public void sendToggle() {
				ClientPacketDistributor.sendToServer(new BulkMinePayloads.ToggleRequest());
			}
		});

		modBus.addListener((RegisterKeyMappingsEvent event) -> {
			event.registerCategory(ClientKeys.TOGGLE.getCategory());
			event.register(ClientKeys.TOGGLE);
		});
		modBus.addListener((RegisterGuiLayersEvent event) ->
				event.registerAboveAll(BulkMine.id("status"), (graphics, deltaTracker) -> BulkMineHud.render(graphics)));

		NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> BulkMineClient.onClientTick(Minecraft.getInstance()));
		NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> BulkMineClient.onDisconnect());
	}

	/** Runs on the client's main thread: NeoForge hands packets over there. */
	static void onState(final BulkMinePayloads.State payload) {
		BulkMineClient.onState(payload.enabled(), payload.cubeSize());
	}
}
