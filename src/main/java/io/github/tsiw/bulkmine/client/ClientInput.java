package io.github.tsiw.bulkmine.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Reads the keyboard directly. Opening a screen releases every key mapping,
 * so while the dial is open the only way to see V let go is to ask the
 * keyboard itself.
 */
public final class ClientInput {
	private ClientInput() {
	}

	/**
	 * The keyboard key this mapping is bound to, or -1 when it is bound to a
	 * mouse button or nothing. Read by name: 26.3 renamed the input types, so
	 * naming one would fail on the other side of that release.
	 */
	public static int keyboardKey(final KeyMapping mapping) {
		String name = mapping.saveString();
		if (!name.startsWith("key.keyboard.") || name.equals("key.keyboard.unknown")) {
			return -1;
		}
		return InputConstants.getKey(name).getValue();
	}

	public static boolean isKeyDown(final int key) {
		if (key < 0) {
			return false;
		}
		//? if >=26.3 {
		/*return InputConstants.isKeyDown(key);
		*///?} else if >=1.21.9 {
		return InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), key);
		//?} else
		/*return InputConstants.isKeyDown(Minecraft.getInstance().getWindow().getWindow(), key);*/
	}
}
