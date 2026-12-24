package cc.asylum.iridium.gradle.dependency

import org.gradle.api.Project
import org.gradle.api.artifacts.ProjectDependency

internal object Declared {

  private val classpathScopes = listOf(
    "implementation",
    "api",
    "compileOnly",
    "runtimeOnly",
  )

  private val scopes = classpathScopes + "annotationProcessor"

  fun classpathModules(project: Project): List<ModuleRef> {
    return collect(project, classpathScopes)
  }

  fun modules(project: Project): List<ModuleRef> {
    return collect(project, scopes)
  }

  private fun collect(project: Project, targetScopes: List<String>): List<ModuleRef> {
    return targetScopes.flatMap { scope ->
      val configuration = project.configurations.findByName(scope) ?: return@flatMap emptyList()
      configuration.dependencies.mapNotNull(ModuleRef::from)
    }
  }

  fun has(project: Project, configuration: String, notation: String): Boolean {
    val dependencies = project.configurations.findByName(configuration)?.dependencies ?: return false
    val coordinates = notation.split(':')

    return dependencies.any { dependency ->
      if (dependency is ProjectDependency) {
        return@any dependency.name == coordinates[1]
      }
      dependency.group == coordinates[0] && dependency.name == coordinates[1]
    }
  }
}
