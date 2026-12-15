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
//? if >=1.20.5 {
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
//?} else {
/*import net.neoforged.neoforge.client.event.RegisterGuiOverlaysEvent;
import net.neoforged.neoforge.event.TickEvent;
*///?}
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
//? if >=1.21.7 {
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
//?} else
/*import net.neoforged.neoforge.network.PacketDistributor;*/
import net.neoforged.neoforge.common.NeoForge;

/**
 * NeoForge's way into {@link BulkMineClient}. Loaded on the client only: as a
 * client-only mod class from 1.20.5, started by NeoForgeEntrypoint before.
 */
//? if >=1.20.5 {
@Mod(value = BulkMine.MOD_ID, dist = Dist.CLIENT)
//?}
public class NeoForgeClientEntrypoint {
	//? if >=1.20.5 {
	public NeoForgeClientEntrypoint(final IEventBus modBus) {
		init(modBus);
	}
	//?}

	static void init(final IEventBus modBus) {
		ClientPlatform.install(new ClientPlatform() {
			@Override
			public boolean canSendToggle() {
				//? if >=1.20.5 {
				return Minecraft.getInstance().getConnection() != null
						&& Minecraft.getInstance().getConnection().hasChannel(BulkMinePayloads.ToggleRequest.TYPE);
				//?} else {
				/*return Minecraft.getInstance().getConnection() != null
						&& Minecraft.getInstance().getConnection().isConnected(BulkMinePayloads.TOGGLE_REQUEST_ID);
				*///?}
			}

			@Override
			public void sendToggle() {
				//? if >=1.21.7 {
				ClientPacketDistributor.sendToServer(new BulkMinePayloads.ToggleRequest());
				//?} else if >=1.20.5 {
				/*PacketDistributor.sendToServer(new BulkMinePayloads.ToggleRequest());
				*///?} else
				/*PacketDistributor.SERVER.noArg().send(new BulkMinePayloads.ToggleRequest());*/
			}

			@Override
			public boolean canSendDial() {
				//? if >=1.20.5 {
				return Minecraft.getInstance().getConnection() != null
						&& Minecraft.getInstance().getConnection().hasChannel(BulkMinePayloads.DialRequest.TYPE);
				//?} else {
				/*return Minecraft.getInstance().getConnection() != null
						&& Minecraft.getInstance().getConnection().isConnected(BulkMinePayloads.DIAL_REQUEST_ID);
				*///?}
			}

			@Override
			public void sendDial(final BulkMinePayloads.DialRequest request) {
				//? if >=1.21.7 {
				ClientPacketDistributor.sendToServer(request);
				//?} else if >=1.20.5 {
				/*PacketDistributor.sendToServer(request);
				*///?} else
				/*PacketDistributor.SERVER.noArg().send(request);*/
			}
		});

		modBus.addListener((RegisterKeyMappingsEvent event) -> {
			//? if >=1.21.9 {
			event.registerCategory(ClientKeys.TOGGLE.getCategory());
			//?}
			event.register(ClientKeys.TOGGLE);
		});
		//? if >=1.20.5 {
		modBus.addListener((RegisterGuiLayersEvent event) ->
				event.registerAboveAll(BulkMine.id("status"), (graphics, deltaTracker) -> BulkMineHud.render(graphics)));

		NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> BulkMineClient.onClientTick(Minecraft.getInstance()));
		//?} else {
		/*modBus.addListener((RegisterGuiOverlaysEvent event) ->
				event.registerAboveAll(BulkMine.id("status"), (gui, graphics, partialTick, width, height) -> BulkMineHud.render(graphics)));

		NeoForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> {
			if (event.phase == TickEvent.Phase.END) {
				BulkMineClient.onClientTick(Minecraft.getInstance());
			}
		});
		*///?}
		NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> BulkMineClient.onDisconnect());
	}

	/** Runs on the client's main thread: NeoForge hands packets over there. */
	static void onState(final BulkMinePayloads.State payload) {
		BulkMineClient.onState(payload.enabled(), payload.cubeSize());
	}

	static void onDialState(final BulkMinePayloads.DialState payload) {
		BulkMineClient.onDialState(payload);
	}
}
