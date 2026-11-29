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

// The Minecraft versions a build's jar is labelled with: its own, or the first
// and last of the builds of its loader that share its mod.mc_compat, since
// those ship as one jar (see stonecutter.properties.toml, tools/jargroups.py).
val compatOf: Map<String, String> = run {
	val text = file("stonecutter.properties.toml").readText().replace("\r\n", "\n")
	val section = Regex("""(?m)^\[(\w+)\."([\d.]+)"]\n((?:(?!\[).*\n?)*)""")
	val compat = Regex("""(?m)^mod\.mc_compat = "(.*)"$""")
	section.findAll(text).mapNotNull { m ->
		compat.find(m.groupValues[3])?.let { "${m.groupValues[2]}-${m.groupValues[1]}" to it.groupValues[1] }
	}.toMap()
}
fun versionKey(mc: String) = mc.split('.').map { it.toInt() }.let { p -> (0 until 4).map { p.getOrElse(it) { 0 } } }
val byVersion = Comparator<String> { a, b ->
	versionKey(a).zip(versionKey(b)).map { (x, y) -> x.compareTo(y) }.firstOrNull { it != 0 } ?: 0
}
subprojects {
	val mc = name.substringBeforeLast('-')
	val loader = name.substringAfterLast('-')
	val group = rootProject.subprojects.map { it.name }
			.filter { it.substringAfterLast('-') == loader && compatOf[it] != null && compatOf[it] == compatOf[name] }
			.map { it.substringBeforeLast('-') }
			.sortedWith(byVersion)
	extra["mcLabel"] = if (group.size > 1) "${group.first()}-${group.last()}" else mc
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
