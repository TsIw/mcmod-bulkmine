// The NeoForge build of one Minecraft version. Stonecutter runs this once per
// "<minecraft>-neoforge" project declared in settings.gradle.kts.

plugins {
	id("net.neoforged.moddev")
}

val minecraft = stonecutter.current.version
stonecutter.properties.tags(minecraft, "neoforge")
fun prop(key: String): String = stonecutter.properties.getAs<String>(key)

val javaVersion = when {
	stonecutter.eval(minecraft, ">=26") -> 25
	stonecutter.eval(minecraft, ">=1.20.5") -> 21
	else -> 17
}

version = "${prop("mod.version")}+neoforge-$minecraft"
group = prop("mod.group")
base.archivesName = prop("mod.id")

// Only this loader's half of src/main/java/.../platform is compiled.
sourceSets.main {
	java {
		exclude("**/platform/fabric/**", "**/platform/forge/**", "**/mixin/forgehud/**")
	}
}

val gametest: SourceSet = sourceSets.create("gametest") {
	compileClasspath += sourceSets.main.get().compileClasspath + sourceSets.main.get().output
	runtimeClasspath += sourceSets.main.get().runtimeClasspath + sourceSets.main.get().output
	java {
		exclude("**/test/fabric/**", "**/test/forge/**")
	}
}

neoForge {
	version = prop("deps.neoforge")

	mods {
		create("bulkmine") {
			sourceSet(sourceSets.main.get())
		}
		// Development only, like the Fabric build's: the shipped jar never
		// contains the tests.
		create("bulkmine_gametest") {
			sourceSet(gametest)
		}
	}

	runs {
		create("gametest") {
			type = "gameTestServer"
			sourceSet = gametest
			gameDirectory = project.file("run")
			systemProperty("bulkmine.test.report", "${layout.buildDirectory.get().asFile}/bulkmine-tests.xml")
		}
		// Starts the real client and drives it: gradlew runClientGametest.
		// Writes PASS or FAIL to build/bulkmine-client.txt.
		create("clientGametest") {
			client()
			sourceSet = gametest
			gameDirectory = project.file("run")
			systemProperty("bulkmine.clienttest", "${layout.buildDirectory.get().asFile}/bulkmine-client.txt")
		}
		create("survey") {
			type = "gameTestServer"
			sourceSet = gametest
			gameDirectory = project.file("run")
			systemProperty("bulkmine.survey", "true")
			systemProperty("bulkmine.survey.seeds", "${findProperty("surveySeeds") ?: 100}")
			systemProperty("bulkmine.survey.forests", "${findProperty("surveyForests") ?: 25}")
		}
	}
}

tasks.named<ProcessResources>("processGametestResources") {
	exclude("fabric.mod.json", "META-INF/mods.toml", "data/bulkmine_gametest/test_instance/**")
}

tasks.processResources {
	val expansions = mapOf(
		"version" to version.toString(),
		"minecraft" to prop("mod.mc_compat"),
		"neoforge" to prop("deps.neoforge-range"),
		"client_mixins" to "",
	)
	inputs.properties(expansions)
	filesMatching(listOf("META-INF/neoforge.mods.toml", "bulkmine.mixins.json")) {
		expand(expansions)
	}
	exclude("fabric.mod.json", "META-INF/mods.toml")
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

tasks.jar {
	from(rootProject.file("LICENSE")) {
		rename { "${it}_${base.archivesName.get()}" }
	}
}
