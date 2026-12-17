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
 * The packets this mod sends. The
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
	public static final Identifier DIAL_REQUEST_ID = BulkMine.id("dial_request");
	public static final Identifier DIAL_STATE_ID = BulkMine.id("dial_state");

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

	/**
	 * Client asks the server, from the dial, to change one setting or to say
	 * where things stand. Its own channel rather than an extension of the
	 * toggle: a server without it then simply does not offer the dial, and
	 * an older server can never mistake a dial request for a toggle.
	 *
	 * @param action one of the {@code ACTION_} constants
	 * @param value  the new value: 0 or 1, or a {@link io.github.tsiw.bulkmine.Role} mask
	 * @param block  the block id the request is about, or empty
	 */
	//? if >=1.20.2 {
	public record DialRequest(int action, int value, String block) implements CustomPacketPayload {
	//?} else
	/*public record DialRequest(int action, int value, String block) {*/
		public static final int ACTION_QUERY = 0;
		public static final int ACTION_BELOW = 1;
		public static final int ACTION_SAME_KIND = 2;
		public static final int ACTION_BLOCK_TOOLS = 3;
		public static final int ACTION_SNEAK_ONLY = 4;
		/**
		 * The client's version, as {@link io.github.tsiw.bulkmine.VersionCheck#encode}
		 * gives it, in {@code value}: the first request a client sends, from 1.5.1.
		 * An older server just answers it, as it does any action it does not know.
		 */
		public static final int ACTION_HELLO = 5;

		//? if >=1.20.5 {
		public static final CustomPacketPayload.Type<DialRequest> TYPE = new CustomPacketPayload.Type<>(DIAL_REQUEST_ID);
		public static final StreamCodec<RegistryFriendlyByteBuf, DialRequest> CODEC =
				StreamCodec.of((buffer, message) -> message.write(buffer), DialRequest::read);

		@Override
		public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
		//?} else if >=1.20.2 {
		/*@Override
		public Identifier id() {
			return DIAL_REQUEST_ID;
		}
		*///?}

		public static DialRequest read(final FriendlyByteBuf buffer) {
			return new DialRequest(buffer.readVarInt(), buffer.readVarInt(), buffer.readUtf(256));
		}

		//? if >=1.20.2 <1.20.5 {
		/*@Override
		*///?}
		public void write(final FriendlyByteBuf buffer) {
			buffer.writeVarInt(action);
			buffer.writeVarInt(value);
			buffer.writeUtf(block, 256);
		}
	}

	/**
	 * Server tells the client, for the dial, the player's settings and where
	 * the block in their hand stands. Sent in answer to every dial request.
	 *
	 * @param flags       the {@code FLAG_} bits
	 * @param block       the block id it is about, or empty
	 * @param listed      the tools the block is listed for, as a role mask
	 * @param effective   the tools that start a bulk break on it now
	 * @param appropriate the tools the game counts as right for it
	 */
	//? if >=1.20.2 {
	public record DialState(int flags, String block, int listed, int effective, int appropriate)
			implements CustomPacketPayload {
	//?} else
	/*public record DialState(int flags, String block, int listed, int effective, int appropriate) {*/
		public static final int FLAG_CUBE_BELOW = 1;
		public static final int FLAG_TREE_BELOW = 1 << 1;
		public static final int FLAG_CUBE_SAME_BLOCK = 1 << 2;
		public static final int FLAG_TREE_OTHER_LEAVES = 1 << 3;
		public static final int FLAG_CAN_MANAGE = 1 << 4;

		//? if >=1.20.5 {
		public static final CustomPacketPayload.Type<DialState> TYPE = new CustomPacketPayload.Type<>(DIAL_STATE_ID);
		public static final StreamCodec<RegistryFriendlyByteBuf, DialState> CODEC =
				StreamCodec.of((buffer, message) -> message.write(buffer), DialState::read);

		@Override
		public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
		//?} else if >=1.20.2 {
		/*@Override
		public Identifier id() {
			return DIAL_STATE_ID;
		}
		*///?}

		public static DialState read(final FriendlyByteBuf buffer) {
			return new DialState(buffer.readVarInt(), buffer.readUtf(256),
					buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt());
		}

		//? if >=1.20.2 <1.20.5 {
		/*@Override
		*///?}
		public void write(final FriendlyByteBuf buffer) {
			buffer.writeVarInt(flags);
			buffer.writeUtf(block, 256);
			buffer.writeVarInt(listed);
			buffer.writeVarInt(effective);
			buffer.writeVarInt(appropriate);
		}

		public boolean has(final int flag) {
			return (flags & flag) != 0;
		}
	}
}
