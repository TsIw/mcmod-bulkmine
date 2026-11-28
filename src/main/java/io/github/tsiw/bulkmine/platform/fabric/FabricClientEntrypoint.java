package io.github.tsiw.bulkmine.platform.fabric;

import io.github.tsiw.bulkmine.BulkMine;
import io.github.tsiw.bulkmine.client.BulkMineClient;
import io.github.tsiw.bulkmine.client.BulkMineHud;
import io.github.tsiw.bulkmine.client.ClientKeys;
import io.github.tsiw.bulkmine.net.BulkMinePayloads;
import io.github.tsiw.bulkmine.platform.ClientPlatform;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;

/** Fabric's way into {@link BulkMineClient}. */
public class FabricClientEntrypoint implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientPlatform.install(new ClientPlatform() {
			@Override
			public boolean canSendToggle() {
				return ClientPlayNetworking.canSend(BulkMinePayloads.ToggleRequest.TYPE);
			}

			@Override
			public void sendToggle() {
				ClientPlayNetworking.send(new BulkMinePayloads.ToggleRequest());
			}
		});

		ClientPlayNetworking.registerGlobalReceiver(BulkMinePayloads.State.TYPE,
				(payload, context) -> BulkMineClient.onState(payload.enabled(), payload.cubeSize()));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> BulkMineClient.onDisconnect());

		KeyMappingHelper.registerKeyMapping(ClientKeys.TOGGLE);
		ClientTickEvents.END_CLIENT_TICK.register(BulkMineClient::onClientTick);
		HudElementRegistry.addLast(BulkMine.id("status"), (graphics, deltaTracker) -> BulkMineHud.render(graphics));
	}
}
