pluginManagement {
    plugins {
        id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
        id("iridium.dev") version "0.0.5"
    }

    if (settings.rootDir.name != "iridium") {
        val local = file("../iridium-conventions")
        if (local.resolve("settings.gradle.kts").isFile) {
            includeBuild(local)
        }
    }

    if (settings.rootDir.name != "iridium") {
        val local = file("../iridium-framework")
        if (local.resolve("settings.gradle.kts").isFile) {
            includeBuild(local)
        }
    }

    repositories {
        gradlePluginPortal()
    }
}



rootProject.name = "iridium-gradle"

include("iridium")
include("iridium-bom")
include("iridium-gradle-plugin")
