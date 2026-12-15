package io.github.tsiw.bulkmine.platform.forge;

import io.github.tsiw.bulkmine.BulkMine;
import io.github.tsiw.bulkmine.client.BulkMineClient;
import io.github.tsiw.bulkmine.client.BulkMineHud;
import io.github.tsiw.bulkmine.client.ClientKeys;
import io.github.tsiw.bulkmine.net.BulkMinePayloads;
import io.github.tsiw.bulkmine.platform.ClientPlatform;
import net.minecraft.client.Minecraft;
//? if >=1.20.6 <1.21 || >=1.21.1 <1.21.6 || >=1.21.8 {
import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
//?}
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

/** Forge's way into {@link BulkMineClient}. Only touched on the client. */
final class ForgeClient {
	private ForgeClient() {
	}

	static void init(final FMLJavaModLoadingContext context) {
		ClientPlatform.install(new ClientPlatform() {
			@Override
			public boolean canSendToggle() {
				return Minecraft.getInstance().getConnection() != null
						&& ForgeNetwork.isPresent(Minecraft.getInstance().getConnection().getConnection());
			}

			@Override
			public void sendToggle() {
				ForgeNetwork.sendToServer(new BulkMinePayloads.ToggleRequest());
			}

			@Override
			public boolean canSendDial() {
				return Minecraft.getInstance().getConnection() != null
						&& ForgeNetwork.isDialPresent(Minecraft.getInstance().getConnection().getConnection());
			}

			@Override
			public void sendDial(final BulkMinePayloads.DialRequest request) {
				ForgeNetwork.sendDialToServer(request);
			}
		});

		// Mod-bus events before 1.21.9; the game's own bus after. 1.21, 1.21.6
		// and 1.21.7 have no HUD event at all: mixin/forgehud draws the line there.
		//? if >=1.21.9 {
		RegisterKeyMappingsEvent.BUS.addListener(event -> event.register(ClientKeys.TOGGLE));
		AddGuiOverlayLayersEvent.BUS.addListener(event ->
				event.getLayeredDraw().add(BulkMine.id("status"), (graphics, deltaTracker) -> BulkMineHud.render(graphics)));
		//?} else if >=1.21.6 {
		/*RegisterKeyMappingsEvent.getBus(context.getModBusGroup()).addListener(event -> event.register(ClientKeys.TOGGLE));
		*///?}
		//? if >=1.21.8 <1.21.9 {
		/*AddGuiOverlayLayersEvent.getBus(context.getModBusGroup()).addListener(event ->
				event.getLayeredDraw().add(BulkMine.id("status"), (graphics, deltaTracker) -> BulkMineHud.render(graphics)));
		*///?}
		//? if >=1.21.6 {
		TickEvent.ClientTickEvent.Post.BUS.addListener(event -> BulkMineClient.onClientTick(Minecraft.getInstance()));
		ClientPlayerNetworkEvent.LoggingOut.BUS.addListener(event -> BulkMineClient.onDisconnect());
		//?} else {
		/*context.getModEventBus().addListener((RegisterKeyMappingsEvent event) -> event.register(ClientKeys.TOGGLE));
		MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> BulkMineClient.onDisconnect());
		*///?}
		// The client tick: its own Post event from 1.20.5, a phase of one event before.
		//? if >=1.20.5 <1.21.6 {
		/*MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent.Post event) -> BulkMineClient.onClientTick(Minecraft.getInstance()));
		*///?} else if <1.20.5 {
		/*MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> {
			if (event.phase == TickEvent.Phase.END) {
				BulkMineClient.onClientTick(Minecraft.getInstance());
			}
		});
		*///?}
		//? if >=1.20.6 <1.21 || >=1.21.1 <1.21.6 {
		/*context.getModEventBus().addListener((AddGuiOverlayLayersEvent event) ->
				event.getLayeredDraw().add(BulkMine.id("status"), (graphics, deltaTracker) -> BulkMineHud.render(graphics)));
		*///?} else if <1.20.6 {
		/*context.getModEventBus().addListener((net.minecraftforge.client.event.RegisterGuiOverlaysEvent event) ->
				event.registerAboveAll("status", (gui, graphics, partialTick, width, height) -> BulkMineHud.render(graphics)));
		*///?}
	}

	static void onState(final BulkMinePayloads.State message) {
		BulkMineClient.onState(message.enabled(), message.cubeSize());
	}

	static void onDialState(final BulkMinePayloads.DialState message) {
		BulkMineClient.onDialState(message);
	}
}
