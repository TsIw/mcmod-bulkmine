plugins {
	id("dev.kikugie.stonecutter")
	id("dev.kikugie.loom-back-compat") apply false
	id("net.neoforged.moddev") version "2.0.149" apply false
	id("net.neoforged.moddev.legacyforge") version "2.0.149" apply false
	id("net.minecraftforge.gradle") version "7.0.41" apply false
}

stonecutter active "26.2-fabric"

stonecutter parameters {
	// The loader is the part of the project name after the dash: 26.2-fabric.
	constants.match(current.project.substringAfterLast('-'), "fabric", "neoforge", "forge")

	// Whole renames only, and only to names the sources never use: a
	// replacement also runs backwards on the versions it does not apply to,
	// so its "new" side must not appear anywhere it could be hit by mistake.
	replacements {
		// 1.21.11 renamed ResourceLocation to Identifier.
		string(current.parsed < "1.21.11") {
			replace("Identifier", "ResourceLocation")
			replace("key.identifier()", "key.location()")
		}
	}
}

// A development run that hangs -- a test server that never starts its tests,
// a client stuck on a screen -- is stopped after twenty minutes, so the other
// builds of a parallel test run (tools/testall.sh) still finish.
subprojects {
	tasks.configureEach {
		if (name.startsWith("run")) {
			timeout = java.time.Duration.ofMinutes(20)
		}
	}
}
