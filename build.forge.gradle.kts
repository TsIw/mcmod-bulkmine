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

version = "${prop("mod.version")}+forge-${extra["mcLabel"]}"
group = prop("mod.group")
base.archivesName = prop("mod.id")

// Forge 1.21, 1.21.6 and 1.21.7 have no event for drawing on the HUD, so
// those draw the status line from a mixin into the game's own HUD rendering.
val hudMixin = stonecutter.eval(minecraftVersion, ">=1.21.6 <1.21.8") ||
		stonecutter.eval(minecraftVersion, ">=1.21 <1.21.1")
// The game test server of Forge 1.21.6 and 1.21.7 is an ordinary server that
// never runs a test (see the gameTestServer run).
val testsByCommand = stonecutter.eval(minecraftVersion, ">=1.21.6 <1.21.8")

// Only this loader's half of src/main/java/.../platform is compiled.
sourceSets.main {
	java {
		exclude("**/platform/fabric/**", "**/platform/neoforge/**")
		if (!hudMixin) {
			exclude("**/mixin/forgehud/**")
		}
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
			// Forge 1.21.6 and 1.21.7 start an ordinary server here, which
			// never runs a test: the test mod starts it by command instead.
			if (testsByCommand) {
				systemProperty("bulkmine.test.byCommand", "true")
				args("--nogui")
			}
		}
	}
}

// Forge 1.21's libraries resolve jopt-simple to 6.0-alpha-3, whose module
// name modlauncher does not find, so the development runs fail to start.
// 1.21.1 and the game itself use 5.0.4.
if (stonecutter.eval(minecraftVersion, ">=1.21 <1.21.1")) {
	configurations.configureEach {
		resolutionStrategy.force("net.sf.jopt-simple:jopt-simple:5.0.4")
	}
}

// The ordinary server those two start listens on a port, and the tests of
// several builds may run at once: port 0 lets the system pick a free one.
if (testsByCommand) {
	tasks.matching { it.name == "runGameTestServer" }.configureEach {
		doFirst {
			val properties = layout.projectDirectory.file("run/server.properties").asFile
			properties.parentFile.mkdirs()
			val lines = if (properties.exists()) properties.readLines().filterNot { it.startsWith("server-port=") } else emptyList()
			properties.writeText((lines + "server-port=0").joinToString(System.lineSeparator()) + System.lineSeparator())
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
	// "57" for one version; "57-61" for a jar shared by several, whose
	// formats differ.
	val format = prop("deps.pack-format")
	val (low, high) = format.split("-").let { it.first() to it.last() }
	val modern = stonecutter.eval(minecraftVersion, ">=1.21.9")
	inputs.property("format", format)
	outputs.dir(packMeta)
	doLast {
		val pack = if (modern) {
			"\"max_format\": $high, \"min_format\": [$low, 0]"
		} else if (low == high) {
			"\"pack_format\": $low"
		} else {
			"\"pack_format\": $low, \"supported_formats\": [$low, $high]"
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
		"client_mixins" to if (hudMixin) "\"forgehud.GuiMixin\"" else "",
		// Only the SRG-named Forge builds (build.legacyforge.gradle.kts) need one.
		"refmap" to "",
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

tasks.jar {
	manifest {
		attributes["MixinConfigs"] = "bulkmine.mixins.json"
	}
	from(rootProject.file("LICENSE")) {
		rename { "${it}_${base.archivesName.get()}" }
	}
}
