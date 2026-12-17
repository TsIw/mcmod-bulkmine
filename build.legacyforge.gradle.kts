// The Forge build of one Minecraft version before 1.20.6. Stonecutter runs
// this once per "<minecraft>-forge" project of those versions declared in
// settings.gradle.kts; newer ones use build.forge.gradle.kts.
//
// A separate build, with ModDevGradle's legacy Forge plugin instead of
// ForgeGradle 7, because these versions of Forge run under SRG names: the jar
// has to be remapped from the Mojang names the sources use (reobfJar) and the
// mixin needs a mapping table (refmap). ForgeGradle 7 does neither.

plugins {
	id("net.neoforged.moddev.legacyforge")
}

val mcVersion = stonecutter.current.version
stonecutter.properties.tags(mcVersion, "forge")
fun prop(key: String): String = stonecutter.properties.getAs<String>(key)

val javaVersion = 17

version = "${prop("mod.version")}+forge-${extra["mcLabel"]}"
group = prop("mod.group")
base.archivesName = prop("mod.id")

// Only this loader's half of src/main/java/.../platform is compiled.
sourceSets.main {
	java {
		exclude("**/platform/fabric/**", "**/platform/neoforge/**", "**/mixin/forgehud/**")
	}
}

val gametest: SourceSet = sourceSets.create("gametest") {
	compileClasspath += sourceSets.main.get().compileClasspath + sourceSets.main.get().output
	runtimeClasspath += sourceSets.main.get().runtimeClasspath + sourceSets.main.get().output
	java {
		exclude("**/test/fabric/**", "**/test/neoforge/**")
	}
}

legacyForge {
	enable {
		forgeVersion = "$mcVersion-${prop("deps.forge")}"
	}

	mods {
		create("bulkmine") {
			sourceSet(sourceSets.main.get())
		}
		// Development only: the shipped jar never contains the tests.
		create("bulkmine_gametest") {
			sourceSet(gametest)
		}
	}

	runs {
		configureEach {
			gameDirectory = project.file("run")
			sourceSet = gametest
		}
		// The client smoke test: gradlew runClient -PclientTest. Writes PASS
		// or FAIL to build/bulkmine-client.txt. Without -PclientTest it is the
		// ordinary development client.
		create("client") {
			client()
			if (project.hasProperty("clientTest")) {
				systemProperty("bulkmine.clienttest", "${layout.buildDirectory.get().asFile}/bulkmine-client.txt")
			}
			// gradlew runClient -PquickPlay=host:port joins that server at once,
			// to try the mod against a real Forge server running the shipped jar.
			findProperty("quickPlay")?.let { programArguments.addAll("--quickPlayMultiplayer", it.toString()) }
		}
		create("gameTestServer") {
			type = "gameTestServer"
			systemProperty("forge.enabledGameTestNamespaces", "bulkmine_gametest")
			systemProperty("bulkmine.test.report", "${layout.buildDirectory.get().asFile}/bulkmine-tests.xml")
		}
	}
}

mixin {
	add(sourceSets.main.get(), "bulkmine.refmap.json")
	config("bulkmine.mixins.json")
}

dependencies {
	annotationProcessor("org.spongepowered:mixin:0.8.5:processor")
}

// Forge ignores a mod's assets and data -- its translations, the test's
// structure -- unless it has a pack.mcmeta, whose format number changes with
// the Minecraft version.
val packMeta = layout.buildDirectory.dir("generated/packmeta")
val generatePackMeta = tasks.register("generatePackMeta") {
	val format = prop("deps.pack-format")
	inputs.property("format", format)
	outputs.dir(packMeta)
	doLast {
		packMeta.get().file("pack.mcmeta").asFile.writeText(
				"{ \"pack\": { \"description\": \"BulkMine resources\", \"pack_format\": $format } }")
	}
}
sourceSets.main { resources.srcDir(generatePackMeta) }
gametest.resources.srcDir(generatePackMeta)

tasks.named<ProcessResources>("processGametestResources") {
	exclude("fabric.mod.json", "META-INF/neoforge.mods.toml", "data/bulkmine_gametest/test_instance/**")
}

tasks.processResources {
	val expansions = mapOf(
		"version" to version.toString(),
		"minecraft" to prop("mod.mc_compat"),
		"forge" to prop("deps.forge-range"),
		"client_mixins" to "",
		"refmap" to "\"refmap\": \"bulkmine.refmap.json\",",
	)
	inputs.properties(expansions)
	filesMatching(listOf("META-INF/mods.toml", "bulkmine.mixins.json", "bulkmine-version.txt")) {
		expand(expansions)
	}
	exclude("fabric.mod.json", "META-INF/neoforge.mods.toml")
}

java {
	toolchain.languageVersion = JavaLanguageVersion.of(javaVersion)
	sourceCompatibility = JavaVersion.toVersion(javaVersion)
	targetCompatibility = JavaVersion.toVersion(javaVersion)
}

tasks.withType<JavaCompile>().configureEach {
	options.release = javaVersion
	options.encoding = "UTF-8"
}

// MIT asks for the notice to travel with every copy, and the jar is the copy
// people actually pass around.
tasks.jar {
	// Where Forge looks for a mod's mixin configs when it is played; these
	// versions do not read them from mods.toml.
	manifest {
		attributes["MixinConfigs"] = "bulkmine.mixins.json"
	}
	from(rootProject.file("LICENSE")) {
		rename { "${it}_${base.archivesName.get()}" }
	}
}
