pluginManagement {
	repositories {
		mavenCentral()
		gradlePluginPortal()
		maven("https://maven.fabricmc.net/") { name = "Fabric" }
		maven("https://maven.neoforged.net/releases/") { name = "NeoForged" }
		maven("https://maven.minecraftforge.net/") { name = "MinecraftForge" }
		maven("https://maven.kikugie.dev/snapshots") { name = "KikuGie Snapshots" }
		maven("https://maven.kikugie.dev/releases") { name = "KikuGie Releases" }
	}
}

plugins {
	id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
	id("dev.kikugie.stonecutter") version "0.10-beta.1"
	id("dev.kikugie.loom-back-compat") version "0.4.1"
}

// One Gradle project per Minecraft version and loader, all built from the one
// src/ tree. Stonecutter rewrites the version- and loader-specific parts of
// the sources (the //? comments) for each of them.
stonecutter {
	create(rootProject) {
		// Forge before 1.20.6 runs under SRG names and builds with its own
		// script (see build.legacyforge.gradle.kts).
		val legacyForge = setOf("1.20", "1.20.1")
		fun script(minecraft: String, loader: String) =
			if (loader == "forge" && minecraft in legacyForge) "build.legacyforge.gradle.kts" else "build.$loader.gradle.kts"
		fun target(minecraft: String, vararg loaders: String) =
			loaders.forEach { version("$minecraft-$it", minecraft).buildscript = script(minecraft, it) }

		for (minecraft in listOf("1.20.6", "1.21", "1.21.1")) {
			target(minecraft, "fabric", "neoforge", "forge")
		}
		// Forge never had a 1.20.5 or a 1.21.2 release. NeoForge's one 1.20.5
		// beta was never published with the files ModDevGradle builds against,
		// and 1.20.6 replaced it within days.
		// Forge 1.20.2-1.20.4 run under SRG names like 1.20.1, but ModDevGradle's
		// legacy plugin, which remaps for that, stops at 1.20.1, and ForgeGradle
		// 7 does not remap at all; they are left out until one of them can.
		// NeoForge 1.20.2 and 1.20.3 were never published with the files
		// ModDevGradle builds against either; NeoForge's own 1.20.4 replaced them.
		target("1.20", "fabric", "forge")
		target("1.20.1", "fabric", "forge")
		target("1.20.2", "fabric")
		target("1.20.3", "fabric")
		target("1.20.4", "fabric", "neoforge")
		target("1.20.5", "fabric")
		target("1.21.2", "fabric", "neoforge")
		for (minecraft in listOf("1.21.3", "1.21.4", "1.21.5", "1.21.6", "1.21.7", "1.21.8", "1.21.9", "1.21.10", "1.21.11", "26.1", "26.1.1", "26.1.2", "26.2", "26.3")) {
			target(minecraft, "fabric", "neoforge", "forge")
		}

		vcsVersion = "26.2-fabric"
	}
}

rootProject.name = "bulkmine"
