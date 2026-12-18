plugins {
    id("net.fabricmc.fabric-loom")
    kotlin("jvm")
}

kotlin {
    jvmToolchain(25)
    sourceSets.main { kotlin.srcDir(rootProject.file("src/shared/kotlin")) }
}

tasks.processResources {
    inputs.property("version", project.version)
    filesMatching("fabric.mod.json") { expand("version" to project.version) }
}

tasks.jar {
    archiveBaseName = "mcrailpids-client"
}
