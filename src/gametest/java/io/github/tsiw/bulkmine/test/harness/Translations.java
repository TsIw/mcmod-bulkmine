package io.github.tsiw.bulkmine.test.harness;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import io.github.tsiw.bulkmine.BulkMine;
import net.minecraft.client.Minecraft;
import net.minecraft.locale.Language;
import net.minecraft.server.packs.resources.Resource;

/**
 * Whether the game took in every message the mod ships. The client tests run
 * in English, so the English file is the one to hold the game to; a file the
 * game cannot parse, or a pack.mcmeta it rejects, leaves keys missing.
 *
 * <p>Read through the game's own resources: on Forge and NeoForge the test
 * classes cannot see the mod's files directly, and the game's view is the
 * one that counts anyway.
 */
public final class Translations {
	private Translations() {
	}

	private static final String FILE = "lang/en_us.json";

	/** The shipped keys the game does not know, or a line saying why none could be checked. */
	public static List<String> missing() {
		List<String> missing = new ArrayList<>();
		Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(BulkMine.id(FILE));
		if (resource.isEmpty()) {
			missing.add("the game has no bulkmine:" + FILE);
			return missing;
		}
		try (InputStream in = resource.get().open()) {
			JsonObject keys = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			Language language = Language.getInstance();
			for (String key : keys.keySet()) {
				if (!language.has(key)) {
					missing.add(key);
				}
			}
		} catch (IOException | RuntimeException e) {
			missing.add("could not read " + FILE + ": " + e);
		}
		return missing;
	}
}
