package cc.asylum.iridium.gradle

import org.gradle.api.Project

internal object IridiumVersions {

  fun of(project: Project): String {
    return project.findProperty("iridium.version") as String? ?: "0.0.1"
  }
}
