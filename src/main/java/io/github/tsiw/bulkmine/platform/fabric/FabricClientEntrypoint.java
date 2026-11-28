package io.github.tsiw.bulkmine.platform.fabric;

import io.github.tsiw.bulkmine.BulkMine;
import io.github.tsiw.bulkmine.client.BulkMineClient;
import io.github.tsiw.bulkmine.client.BulkMineHud;
import io.github.tsiw.bulkmine.client.ClientKeys;
import io.github.tsiw.bulkmine.net.BulkMinePayloads;
import io.github.tsiw.bulkmine.platform.ClientPlatform;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
//? if >=26.1 {
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
//?} else
/*import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;*/
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
//? if >=1.21.6 {
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
//?} else
/*import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;*/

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

		//? if >=26.1 {
		KeyMappingHelper.registerKeyMapping(ClientKeys.TOGGLE);
		//?} else
		/*KeyBindingHelper.registerKeyBinding(ClientKeys.TOGGLE);*/
		ClientTickEvents.END_CLIENT_TICK.register(BulkMineClient::onClientTick);
		//? if >=1.21.6 {
		HudElementRegistry.addLast(BulkMine.id("status"), (graphics, deltaTracker) -> BulkMineHud.render(graphics));
		//?} else
		/*HudRenderCallback.EVENT.register((graphics, deltaTracker) -> BulkMineHud.render(graphics));*/
	}
}
