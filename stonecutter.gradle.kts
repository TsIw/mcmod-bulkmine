plugins {
	id("dev.kikugie.stonecutter")
	id("dev.kikugie.loom-back-compat") apply false
	id("net.neoforged.moddev") version "2.0.149" apply false
	id("net.minecraftforge.gradle") version "7.0.41" apply false
}

stonecutter active "26.2-fabric"

stonecutter parameters {
	// The loader is the part of the project name after the dash: 26.2-fabric.
	constants.match(current.project.substringAfterLast('-'), "fabric", "neoforge", "forge")
}
