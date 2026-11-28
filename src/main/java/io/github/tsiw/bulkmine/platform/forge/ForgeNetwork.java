package io.github.tsiw.bulkmine.platform.forge;

import io.github.tsiw.bulkmine.BulkMine;
import io.github.tsiw.bulkmine.net.BulkMinePayloads;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.SimpleChannel;

/**
 * The mod's two packets on Forge's own channel. Optional, so a client or
 * server without the mod can still connect; the HUD then says the server
 * does not support it.
 */
final class ForgeNetwork {
	private ForgeNetwork() {
	}

	static final SimpleChannel CHANNEL = ChannelBuilder.named(BulkMine.id("main"))
			.networkProtocolVersion(1)
			.optional()
			.simpleChannel()
			.messageBuilder(BulkMinePayloads.ToggleRequest.class, NetworkDirection.PLAY_TO_SERVER)
			.encoder((message, buffer) -> { })
			.decoder(buffer -> new BulkMinePayloads.ToggleRequest())
			.consumerMainThread((message, context) -> {
				ServerPlayer player = context.getSender();
				if (player != null) {
					BulkMine.onToggleRequest(player);
				}
			})
			.add()
			.messageBuilder(BulkMinePayloads.State.class, NetworkDirection.PLAY_TO_CLIENT)
			.encoder((message, buffer) -> {
				buffer.writeBoolean(message.enabled());
				buffer.writeVarInt(message.cubeSize());
			})
			.decoder(buffer -> new BulkMinePayloads.State(buffer.readBoolean(), buffer.readVarInt()))
			.consumerMainThread((message, context) -> ForgeClient.onState(message))
			.add();

	/** Forces the channel above to exist; it registers as the class loads. */
	static void init() {
	}
}
