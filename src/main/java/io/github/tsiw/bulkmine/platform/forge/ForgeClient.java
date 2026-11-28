package io.github.tsiw.bulkmine.platform.forge;

import io.github.tsiw.bulkmine.BulkMine;
import io.github.tsiw.bulkmine.client.BulkMineClient;
import io.github.tsiw.bulkmine.client.BulkMineHud;
import io.github.tsiw.bulkmine.client.ClientKeys;
import io.github.tsiw.bulkmine.net.BulkMinePayloads;
import io.github.tsiw.bulkmine.platform.ClientPlatform;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.network.PacketDistributor;

/** Forge's way into {@link BulkMineClient}. Only touched on the client. */
final class ForgeClient {
	private ForgeClient() {
	}

	static void init() {
		ClientPlatform.install(new ClientPlatform() {
			@Override
			public boolean canSendToggle() {
				return Minecraft.getInstance().getConnection() != null
						&& ForgeNetwork.CHANNEL.isRemotePresent(Minecraft.getInstance().getConnection().getConnection());
			}

			@Override
			public void sendToggle() {
				ForgeNetwork.CHANNEL.send(new BulkMinePayloads.ToggleRequest(), PacketDistributor.SERVER.noArg());
			}
		});

		RegisterKeyMappingsEvent.BUS.addListener(event -> event.register(ClientKeys.TOGGLE));
		AddGuiOverlayLayersEvent.BUS.addListener(event ->
				event.getLayeredDraw().add(BulkMine.id("status"), (graphics, deltaTracker) -> BulkMineHud.render(graphics)));
		TickEvent.ClientTickEvent.Post.BUS.addListener(event -> BulkMineClient.onClientTick(Minecraft.getInstance()));
		ClientPlayerNetworkEvent.LoggingOut.BUS.addListener(event -> BulkMineClient.onDisconnect());
	}

	static void onState(final BulkMinePayloads.State message) {
		BulkMineClient.onState(message.enabled(), message.cubeSize());
	}
}
