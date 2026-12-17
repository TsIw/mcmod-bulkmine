// The Fabric build of one Minecraft version. Stonecutter runs this once per
// "<minecraft>-fabric" project declared in settings.gradle.kts.

plugins {
	id("dev.kikugie.loom-back-compat")
}

val minecraft = stonecutter.current.version
stonecutter.properties.tags(minecraft, "fabric")
fun prop(key: String): String = stonecutter.properties.getAs<String>(key)

val javaVersion = when {
	stonecutter.eval(minecraft, ">=26") -> 25
	stonecutter.eval(minecraft, ">=1.20.5") -> 21
	else -> 17
}

version = "${prop("mod.version")}+fabric-${extra["mcLabel"]}"
group = prop("mod.group")
base.archivesName = prop("mod.id")

// BulkMine 1.3 kept player settings in Fabric attachments, and only ever ran
// on 26.x; older builds have none to move over (and older Fabric APIs have no
// attachments at all).
val legacySettings = stonecutter.eval(minecraft, ">=26.1")

// Only this loader's half of src/main/java/.../platform is compiled.
sourceSets.main {
	java {
		exclude("**/platform/neoforge/**", "**/platform/forge/**", "**/bulkmine/mixin/**")
		if (!legacySettings) {
			exclude("**/platform/fabric/LegacySettings.java")
		}
	}
}

val clientTestApi = stonecutter.eval(minecraft, ">=1.21.4")
// The mod page's pictures are taken on one version only (ScreenshotTour).
val screenshotTour = stonecutter.eval(minecraft, ">=26.2")

val gametest: SourceSet = sourceSets.create("gametest") {
	compileClasspath += sourceSets.main.get().compileClasspath + sourceSets.main.get().output
	runtimeClasspath += sourceSets.main.get().runtimeClasspath + sourceSets.main.get().output
	java {
		exclude("**/test/neoforge/**", "**/test/forge/**")
		if (!legacySettings) {
			exclude("**/test/fabric/AttachmentProbe.java")
		}
		// Fabric's client test API starts at 1.21.4; older versions are
		// driven by ClientDriver instead (see the clientGametest run).
		if (!clientTestApi) {
			exclude("**/test/fabric/ClientSmokeTest.java")
			exclude("**/test/fabric/DialCheck.java")
		}
		if (!screenshotTour) {
			exclude("**/test/fabric/ScreenshotTour.java")
		}
	}
}

tasks.named<ProcessResources>("processGametestResources") {
	exclude("META-INF/**", "data/bulkmine_gametest/test_instance/**")
	inputs.property("legacySettings", legacySettings)
	inputs.property("screenshotTour", screenshotTour)
	filesMatching("fabric.mod.json") {
		filter { line ->
			when {
				!legacySettings && line.contains("AttachmentProbe") -> ""
				// The entry before it then ends the list, with no comma after it.
				!screenshotTour && line.contains("ClientSmokeTest") -> line.trimEnd().removeSuffix(",")
				!screenshotTour && line.contains("ScreenshotTour") -> ""
				else -> line
			}
		}
	}
}

loom {
	mods {
		create("bulkmine") {
			sourceSet(sourceSets.main.get())
		}

		// A separate dev-only mod. Keeping the fabric-gametest entrypoint out
		// of the shipped fabric.mod.json matters: the released jar does not
		// contain the test classes, so declaring it there would crash any
		// install that has the game test API present.
		create("bulkmine-gametest") {
			sourceSet(gametest)
		}
	}

	runs {
		// gradlew runClient -PquickPlay=host:port [-Pusername=Name] joins that
		// server at once, to try the mod against a real server running a
		// shipped jar. A fixed name keeps the same offline UUID across runs.
		named("client") {
			findProperty("quickPlay")?.let { programArgs("--quickPlayMultiplayer", it.toString()) }
			findProperty("username")?.let { programArgs("--username", it.toString()) }
		}

		create("gametest") {
			server()
			configName = "Game Test"
			source(gametest)
			vmArg("-Dfabric-api.gametest")
			vmArg("-Dfabric-api.gametest.report-file=${layout.buildDirectory.get().asFile}/junit.xml")
			vmArg("-Dbulkmine.test.report=${layout.buildDirectory.get().asFile}/bulkmine-tests.xml")
		}

		// Starts the real client and drives it: gradlew runClientGametest.
		// The server game tests never load the client half of the mod.
		create("clientGametest") {
			client()
			configName = "Client Game Test"
			source(gametest)
			// gradlew runClientGametest -PclientShots [-PshotSize=1280x720]:
			// the mod page's pictures instead of the test (ScreenshotTour).
			if (screenshotTour && project.hasProperty("clientShots")) {
				vmArg("-Dbulkmine.shots=${layout.buildDirectory.get().asFile}/bulkmine-shots")
				vmArg("-Dbulkmine.shots.size=${findProperty("shotSize") ?: "1920x1080"}")
			}
			if (clientTestApi) {
				vmArg("-Dfabric.client.gametest")
				vmArg("-Dbulkmine.clienttest.result=${layout.buildDirectory.get().asFile}/bulkmine-client.txt")
			} else {
				vmArg("-Dbulkmine.clienttest=${layout.buildDirectory.get().asFile}/bulkmine-client.txt")
			}
		}

		// Measures how much of a grown tree a swing leaves, over many seeds:
		// gradlew runSurvey [-PsurveySeeds=100] [-PsurveyForests=25].
		// Writes run/bulkmine-survey/*.txt. Too slow for every test run.
		create("survey") {
			server()
			configName = "Tree Survey"
			source(gametest)
			vmArg("-Dfabric-api.gametest")
			vmArg("-Dbulkmine.survey=true")
			vmArg("-Dbulkmine.survey.seeds=${findProperty("surveySeeds") ?: 100}")
			vmArg("-Dbulkmine.survey.forests=${findProperty("surveyForests") ?: 25}")
			vmArg("-Dfabric-api.gametest.report-file=${layout.buildDirectory.get().asFile}/survey-junit.xml")
		}
	}
}

dependencies {
	minecraft("com.mojang:minecraft:$minecraft")
	if (stonecutter.eval(minecraft, "<26")) {
		mappings(loom.officialMojangMappings())
	}
	modImplementation("net.fabricmc:fabric-loader:${prop("deps.fabric-loader")}")
	modImplementation("net.fabricmc.fabric-api:fabric-api:${prop("deps.fabric-api")}")
}

tasks.processResources {
	val expansions = mapOf(
		"version" to version.toString(),
		"minecraft" to prop("mod.mc_compat"),
		"java" to javaVersion.toString(),
		"fabric_loader" to prop("deps.fabric-loader"),
	)
	inputs.properties(expansions)
	filesMatching(listOf("fabric.mod.json", "bulkmine-version.txt")) {
		expand(expansions)
	}
	// The other loaders' metadata.
	exclude("META-INF/**", "bulkmine.mixins.json")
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
	from(rootProject.file("LICENSE")) {
		rename { "${it}_${base.archivesName.get()}" }
	}
}
