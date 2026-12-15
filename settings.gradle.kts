pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "iridium-gradle"

include("iridium-catalog")
include("iridium-platform")
include("iridium-conventions")
include("iridium-gradle-plugin")
