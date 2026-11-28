// The Forge build of one Minecraft version. Stonecutter runs this once per
// "<minecraft>-forge" project declared in settings.gradle.kts.

plugins {
	id("net.minecraftforge.gradle")
}

val minecraftVersion = stonecutter.current.version
stonecutter.properties.tags(minecraftVersion, "forge")
fun prop(key: String): String = stonecutter.properties.getAs<String>(key)

val javaVersion = when {
	stonecutter.eval(minecraftVersion, ">=26") -> 25
	stonecutter.eval(minecraftVersion, ">=1.20.5") -> 21
	else -> 17
}

version = "${prop("mod.version")}+forge-$minecraftVersion"
group = prop("mod.group")
base.archivesName = prop("mod.id")

// Only this loader's half of src/main/java/.../platform is compiled.
sourceSets.main {
	java {
		exclude("**/platform/fabric/**", "**/platform/neoforge/**")
	}
}

val gametest: SourceSet = sourceSets.create("gametest") {
	compileClasspath += sourceSets.main.get().compileClasspath + sourceSets.main.get().output
	runtimeClasspath += sourceSets.main.get().runtimeClasspath + sourceSets.main.get().output
	java {
		exclude("**/test/fabric/**", "**/test/neoforge/**")
	}
}

minecraft {
	if (stonecutter.eval(minecraftVersion, "<26")) {
		mappings("official", minecraftVersion)
	}

	runs {
		configureEach {
			workingDir.convention(layout.projectDirectory.dir("run"))
			// Mixin finds the config here in development, and in the jar's
			// manifest otherwise.
			args("--mixin.config=bulkmine.mixins.json")
		}
		// The client smoke test: gradlew runClient -PclientTest. Writes PASS
		// or FAIL to build/bulkmine-client.txt. Without -PclientTest it is the
		// ordinary development client.
		register("client") {
			if (project.hasProperty("clientTest")) {
				systemProperty("bulkmine.clienttest", "${layout.buildDirectory.get().asFile}/bulkmine-client.txt")
			}
		}
		register("gameTestServer") {
			systemProperty("forge.enabledGameTestNamespaces", "bulkmine_gametest")
			systemProperty("bulkmine.test.report", "${layout.buildDirectory.get().asFile}/bulkmine-tests.xml")
		}
	}
}

repositories {
	minecraft.mavenizer(this)
	maven(fg.forgeMaven)
	maven(fg.minecraftLibsMaven)
	mavenCentral()
}

dependencies {
	// The test mod rides along in development runs, which take their
	// classpath from the main source set. Runtime only: never in the jar.
	runtimeOnly(gametest.output)
	implementation(minecraft.dependency("net.minecraftforge:forge:$minecraftVersion-${prop("deps.forge")}"))
	// Writes the mixin's mapping table for versions Forge runs under SRG
	// names. From 1.20.6 Forge runs under Mojang's names, which the sources
	// already use, and needs none.
	if (stonecutter.eval(minecraftVersion, "<1.20.6")) {
		annotationProcessor("org.spongepowered:mixin:0.8.7:processor")
	}
}

// Forge ignores a mod's assets and data -- its translations, the test's
// definition -- unless it has a pack.mcmeta, whose format number changes with
// the Minecraft version.
val packMeta = layout.buildDirectory.dir("generated/packmeta")
val generatePackMeta = tasks.register("generatePackMeta") {
	val format = prop("deps.pack-format")
	val modern = stonecutter.eval(minecraftVersion, ">=1.21.9")
	inputs.property("format", format)
	outputs.dir(packMeta)
	doLast {
		val pack = if (modern) {
			"\"max_format\": $format, \"min_format\": [$format, 0]"
		} else {
			"\"pack_format\": $format"
		}
		packMeta.get().file("pack.mcmeta").asFile.writeText(
				"{ \"pack\": { \"description\": \"BulkMine resources\", $pack } }")
	}
}
sourceSets.main { resources.srcDir(generatePackMeta) }
gametest.resources.srcDir(generatePackMeta)

tasks.named<ProcessResources>("processGametestResources") {
	exclude("fabric.mod.json", "META-INF/neoforge.mods.toml")
}

tasks.processResources {
	val expansions = mapOf(
		"version" to version.toString(),
		"minecraft" to prop("mod.mc_compat"),
		"forge" to prop("deps.forge-range"),
	)
	inputs.properties(expansions)
	filesMatching("META-INF/mods.toml") {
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

tasks.jar {
	manifest {
		attributes["MixinConfigs"] = "bulkmine.mixins.json"
	}
	from(rootProject.file("LICENSE")) {
		rename { "${it}_${base.archivesName.get()}" }
	}
}
