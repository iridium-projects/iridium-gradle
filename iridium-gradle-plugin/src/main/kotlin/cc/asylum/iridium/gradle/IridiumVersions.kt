package cc.asylum.iridium.gradle

import org.gradle.api.Project

internal object IridiumVersions {

    fun of(project: Project): String {
        return project.providers.gradleProperty("iridium.version")
            .orElse(IridiumManifest.IRIDIUM_VERSION)
            .get()
    }

    fun platformOf(project: Project): String {
        return project.providers.gradleProperty("iridium.platform.version")
            .orElse(IridiumManifest.PLATFORM_VERSION)
            .get()
    }
}
