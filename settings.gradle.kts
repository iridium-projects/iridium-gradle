pluginManagement {
    if (settings.rootDir.name != "iridium") {
        val local = file("../iridium-conventions")
        if (local.resolve("settings.gradle.kts").isFile) {
            includeBuild(local)
        }
    }

    repositories {
        maven {
            url = uri("https://nexus.int.yyuh.de/repository/maven-public")
        }
        maven {
            url = uri("https://nexus.int.yyuh.de/repository/maven-snapshots")
        }
        maven {
            url = uri("https://maven.iridium4j.io/releases")
        }
        gradlePluginPortal()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
    id("iridium.dev") version "0.0.4"
}

rootProject.name = "iridium-gradle"

include("iridium")
include("iridium-bom")
include("iridium-gradle-plugin")
