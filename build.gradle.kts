plugins {
    id("net.fabricmc.fabric-loom") version "1.20.2"
    kotlin("jvm") version "2.5.0"
}

group = "cc.cclvi"
version = "0.1.0"

allprojects {
    group = rootProject.group
    version = rootProject.version
    repositories { mavenCentral() }
    pluginManager.withPlugin("net.fabricmc.fabric-loom") {
        dependencies {
            minecraft("com.mojang:minecraft:26.3")
            implementation("net.fabricmc:fabric-loader:0.20.1")
            implementation("net.fabricmc.fabric-api:fabric-api:0.169.4+26.3")
            implementation("net.fabricmc:fabric-language-kotlin:1.14.4+kotlin.2.5.0")
        }
    }
}

loom {
    serverOnlyMinecraftJar()
}

dependencies {
    testImplementation(kotlin("test-junit5"))
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

kotlin {
    jvmToolchain(25)
    sourceSets.main { kotlin.srcDir("src/shared/kotlin") }
}

tasks.test {
    workingDir = layout.buildDirectory.get().asFile
    useJUnitPlatform()
}

tasks.processResources {
    inputs.property("version", project.version)
    filesMatching("fabric.mod.json") { expand("version" to project.version) }
}

fabricApi {
    configureTests {
        createSourceSet = true
        modId = "mcrailpids-test"
        enableClientGameTests = false
        eula = false
    }
}

loom.runs.named("gameTest") {
    property("mcrailpids.fastCarts", providers.gradleProperty("fastCarts").getOrElse("false"))
}
