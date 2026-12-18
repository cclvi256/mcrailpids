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

dependencies {
    testImplementation(kotlin("test-junit5"))
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}

// Launching the graphical test requires a display and Minecraft assets.
if (providers.gradleProperty("clientTests").isPresent) {
    fabricApi {
        configureTests {
            createSourceSet = true
            modId = "mcrailpids-client-test"
            enableGameTests = false
            enableClientGameTests = true
            eula = false
        }
    }
}
