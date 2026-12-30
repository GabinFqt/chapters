pluginManagement {
    repositories {
        gradlePluginPortal()
        maven("https://maven.neoforged.net/releases")
        maven("https://maven.kikugie.dev/releases")
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
    id("dev.kikugie.stonecutter") version "0.10.2"
}

rootProject.name = "chapters"

// One project for each Minecraft that Chapters supports, in versions/<name>/. They share src/ and build.gradle.kts.
// CONTRIBUTING.md says how to add one.
stonecutter {
    create(rootProject) {
        version("1.21.1", "1.21.1")
        version("26.1", "26.1.2")
        // The form that src/ has in every commit.
        vcsVersion = "1.21.1"
    }
}
