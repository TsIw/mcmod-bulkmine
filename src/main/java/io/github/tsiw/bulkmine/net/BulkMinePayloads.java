package io.github.tsiw.bulkmine.net;

import io.github.tsiw.bulkmine.BulkMine;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
//? if >=1.20.5 {
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
//?}
//? if >=1.20.2 {
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//?}

/**
 * The two packets this mod sends. The
 * ids and contents are the same on every loader, so a client and a server
 * on different loaders still understand each other.
 *
 * <p>Each says how it is written and read ({@link ToggleRequest#write},
 * {@link State#read}) once, and every version builds what its loaders want
 * from that: a stream codec from 1.20.5, a payload with an id from 1.20.2,
 * a plain channel before.
 */
public final class BulkMinePayloads {
	private BulkMinePayloads() {
	}

	public static final Identifier TOGGLE_REQUEST_ID = BulkMine.id("toggle_request");
	public static final Identifier STATE_ID = BulkMine.id("state");

	/**
	 * Client asks the server to flip its state. Deliberately carries no value:
	 * the server owns the state, the client only requests a change.
	 */
	//? if >=1.20.2 {
	public record ToggleRequest() implements CustomPacketPayload {
	//?} else
	/*public record ToggleRequest() {*/
		//? if >=1.20.5 {
		public static final CustomPacketPayload.Type<ToggleRequest> TYPE = new CustomPacketPayload.Type<>(TOGGLE_REQUEST_ID);
		public static final StreamCodec<RegistryFriendlyByteBuf, ToggleRequest> CODEC =
				StreamCodec.of((buffer, message) -> message.write(buffer), ToggleRequest::read);

		@Override
		public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
		//?} else if >=1.20.2 {
		/*@Override
		public Identifier id() {
			return TOGGLE_REQUEST_ID;
		}
		*///?}

		public static ToggleRequest read(final FriendlyByteBuf buffer) {
			return new ToggleRequest();
		}

		//? if >=1.20.2 <1.20.5 {
		/*@Override
		*///?}
		public void write(final FriendlyByteBuf buffer) {
		}
	}

	/**
	 * Server tells the client what the state actually is, on join and on
	 * change. Carries the cube size too, because the HUD shows it.
	 */
	//? if >=1.20.2 {
	public record State(boolean enabled, int cubeSize) implements CustomPacketPayload {
	//?} else
	/*public record State(boolean enabled, int cubeSize) {*/
		//? if >=1.20.5 {
		public static final CustomPacketPayload.Type<State> TYPE = new CustomPacketPayload.Type<>(STATE_ID);
		public static final StreamCodec<RegistryFriendlyByteBuf, State> CODEC =
				StreamCodec.of((buffer, message) -> message.write(buffer), State::read);

		@Override
		public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
		//?} else if >=1.20.2 {
		/*@Override
		public Identifier id() {
			return STATE_ID;
		}
		*///?}

		public static State read(final FriendlyByteBuf buffer) {
			return new State(buffer.readBoolean(), buffer.readVarInt());
		}

		//? if >=1.20.2 <1.20.5 {
		/*@Override
		*///?}
		public void write(final FriendlyByteBuf buffer) {
			buffer.writeBoolean(enabled);
			buffer.writeVarInt(cubeSize);
		}
	}
}
