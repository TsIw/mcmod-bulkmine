package io.github.tsiw.bulkmine.platform;

import io.github.tsiw.bulkmine.net.BulkMinePayloads;

/** What the shared client code needs from the mod loader. */
public interface ClientPlatform {
	/** Whether the server can receive the toggle request, which is whether it has the mod. */
	boolean canSendToggle();

	/** Asks the server to step the toggle. */
	void sendToggle();

	/** Whether the server has the dial's channel; without it V only toggles. */
	boolean canSendDial();

	void sendDial(BulkMinePayloads.DialRequest request);

	static ClientPlatform get() {
		return Holder.platform;
	}

	static void install(final ClientPlatform platform) {
		Holder.platform = platform;
	}

	final class Holder {
		private Holder() {
		}

		private static ClientPlatform platform;
	}
}
