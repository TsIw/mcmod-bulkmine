package io.github.tsiw.bulkmine.platform.forge;

import io.github.tsiw.bulkmine.BulkMine;
import io.github.tsiw.bulkmine.net.BulkMinePayloads;
import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.PacketDistributor;
//? if >=1.20.2 {
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.SimpleChannel;
//?} else {
/*import java.util.Optional;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
*///?}

/**
 * The mod's two packets on Forge's own channel. Optional, so a client or
 * server without the mod can still connect; the HUD then says the server
 * does not support it.
 *
 * <p>Forge rebuilt its channels in 1.20.2; everything that touches the channel
 * goes through the methods here, so the two versions of it stay in this file.
 */
final class ForgeNetwork {
	private ForgeNetwork() {
	}

	//? if >=1.20.2 {
	private static final SimpleChannel CHANNEL = ChannelBuilder.named(BulkMine.id("main"))
			.networkProtocolVersion(1)
			.optional()
			.simpleChannel()
			.messageBuilder(BulkMinePayloads.ToggleRequest.class, NetworkDirection.PLAY_TO_SERVER)
			.encoder(BulkMinePayloads.ToggleRequest::write)
			.decoder(BulkMinePayloads.ToggleRequest::read)
			.consumerMainThread((message, context) -> {
				ServerPlayer player = context.getSender();
				if (player != null) {
					BulkMine.onToggleRequest(player);
				}
			})
			.add()
			.messageBuilder(BulkMinePayloads.State.class, NetworkDirection.PLAY_TO_CLIENT)
			.encoder(BulkMinePayloads.State::write)
			.decoder(BulkMinePayloads.State::read)
			.consumerMainThread((message, context) -> ForgeClient.onState(message))
			.add();

	/**
	 * The dial on a channel of its own, so a server that has the mod but not
	 * yet the dial is told apart: its toggle channel is there, this one not.
	 */
	private static final SimpleChannel DIAL = ChannelBuilder.named(BulkMine.id("dial"))
			.networkProtocolVersion(1)
			.optional()
			.simpleChannel()
			.messageBuilder(BulkMinePayloads.DialRequest.class, NetworkDirection.PLAY_TO_SERVER)
			.encoder(BulkMinePayloads.DialRequest::write)
			.decoder(BulkMinePayloads.DialRequest::read)
			.consumerMainThread((message, context) -> {
				ServerPlayer player = context.getSender();
				if (player != null) {
					BulkMine.onDialRequest(player, message);
				}
			})
			.add()
			.messageBuilder(BulkMinePayloads.DialState.class, NetworkDirection.PLAY_TO_CLIENT)
			.encoder(BulkMinePayloads.DialState::write)
			.decoder(BulkMinePayloads.DialState::read)
			.consumerMainThread((message, context) -> ForgeClient.onDialState(message))
			.add();
	//?} else {
	/*private static final String PROTOCOL = "1";
	// Accepting "absent" on both sides is what makes the channel optional.
	private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(BulkMine.id("main"), () -> PROTOCOL,
			version -> PROTOCOL.equals(version) || NetworkRegistry.ABSENT.version().equals(version)
					|| NetworkRegistry.ACCEPTVANILLA.equals(version),
			version -> PROTOCOL.equals(version) || NetworkRegistry.ABSENT.version().equals(version)
					|| NetworkRegistry.ACCEPTVANILLA.equals(version));

	static {
		CHANNEL.registerMessage(0, BulkMinePayloads.ToggleRequest.class,
				BulkMinePayloads.ToggleRequest::write, BulkMinePayloads.ToggleRequest::read,
				(message, context) -> {
					context.get().enqueueWork(() -> {
						ServerPlayer player = context.get().getSender();
						if (player != null) {
							BulkMine.onToggleRequest(player);
						}
					});
					context.get().setPacketHandled(true);
				}, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(1, BulkMinePayloads.State.class,
				BulkMinePayloads.State::write, BulkMinePayloads.State::read,
				(message, context) -> {
					context.get().enqueueWork(() -> ForgeClient.onState(message));
					context.get().setPacketHandled(true);
				}, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
	}

	private static final SimpleChannel DIAL = NetworkRegistry.newSimpleChannel(BulkMine.id("dial"), () -> PROTOCOL,
			version -> PROTOCOL.equals(version) || NetworkRegistry.ABSENT.version().equals(version)
					|| NetworkRegistry.ACCEPTVANILLA.equals(version),
			version -> PROTOCOL.equals(version) || NetworkRegistry.ABSENT.version().equals(version)
					|| NetworkRegistry.ACCEPTVANILLA.equals(version));

	static {
		DIAL.registerMessage(0, BulkMinePayloads.DialRequest.class,
				BulkMinePayloads.DialRequest::write, BulkMinePayloads.DialRequest::read,
				(message, context) -> {
					context.get().enqueueWork(() -> {
						ServerPlayer player = context.get().getSender();
						if (player != null) {
							BulkMine.onDialRequest(player, message);
						}
					});
					context.get().setPacketHandled(true);
				}, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		DIAL.registerMessage(1, BulkMinePayloads.DialState.class,
				BulkMinePayloads.DialState::write, BulkMinePayloads.DialState::read,
				(message, context) -> {
					context.get().enqueueWork(() -> ForgeClient.onDialState(message));
					context.get().setPacketHandled(true);
				}, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
	}
	*///?}

	/** Forces the channel above to exist; it registers as the class loads. */
	static void init() {
	}

	/** Whether the other end of this connection has the mod's channel. */
	static boolean isPresent(final Connection connection) {
		//? if <1.20.2 {
		/*// A connection with no network channel behind it (a game test's mock
		// player) has nothing to ask; Forge 1.20.1 would fail asking.
		if (connection.channel() == null) {
			return false;
		}
		*///?}
		return CHANNEL.isRemotePresent(connection);
	}

	/** Whether the other end has the dial's channel. */
	static boolean isDialPresent(final Connection connection) {
		//? if <1.20.2 {
		/*if (connection.channel() == null) {
			return false;
		}
		*///?}
		return DIAL.isRemotePresent(connection);
	}

	static void sendDialToServer(final BulkMinePayloads.DialRequest message) {
		//? if >=1.20.2 {
		DIAL.send(message, PacketDistributor.SERVER.noArg());
		//?} else
		/*DIAL.sendToServer(message);*/
	}

	static void sendDialToPlayer(final ServerPlayer player, final BulkMinePayloads.DialState message) {
		//? if >=1.20.2 {
		DIAL.send(message, PacketDistributor.PLAYER.with(player));
		//?} else
		/*DIAL.send(PacketDistributor.PLAYER.with(() -> player), message);*/
	}

	static void sendToServer(final BulkMinePayloads.ToggleRequest message) {
		//? if >=1.20.2 {
		CHANNEL.send(message, PacketDistributor.SERVER.noArg());
		//?} else
		/*CHANNEL.sendToServer(message);*/
	}

	static void sendToPlayer(final ServerPlayer player, final BulkMinePayloads.State message) {
		//? if >=1.20.2 {
		CHANNEL.send(message, PacketDistributor.PLAYER.with(player));
		//?} else
		/*CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);*/
	}
}
