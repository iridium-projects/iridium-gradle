package cc.asylum.iridium.gradle.dependency

import org.gradle.api.Project
import org.gradle.api.artifacts.ProjectDependency

internal object Contributions {

  fun add(project: Project, configuration: String, notation: String) {
    if (Declared.has(project, configuration, notation)) {
      return
    }

    project.dependencies.add(configuration, notation)
  }

  fun mirror(project: Project, from: ModuleRef, configuration: String) {
    val target = project.configurations.findByName(configuration) ?: return
    val already = target.dependencies.any { dependency ->
      if (from.projectPath != null && dependency is ProjectDependency) {
        return@any dependency.path == from.projectPath
      }

      dependency.group == from.group && dependency.name == from.name
    }

    if (already) {
      return
    }

    val path = from.projectPath
    if (path != null) {
      project.dependencies.add(configuration, project.project(path))
      return
    }

    val notation = from.notation() ?: return
    project.dependencies.add(configuration, notation)
  }
}
