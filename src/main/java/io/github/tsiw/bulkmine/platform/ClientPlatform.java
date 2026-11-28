package io.github.tsiw.bulkmine.platform;

/** What the shared client code needs from the mod loader. */
public interface ClientPlatform {
	/** Whether the server can receive the toggle request, which is whether it has the mod. */
	boolean canSendToggle();

	/** Asks the server to step the toggle. */
	void sendToggle();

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
