package cc.asylum.iridium.gradle.dependency

import cc.asylum.iridium.gradle.model.Coordinates
import org.gradle.api.artifacts.Dependency
import org.gradle.api.artifacts.ProjectDependency

internal data class ModuleRef(
    val group: String?,
    val name: String,
    val version: String?,
    val projectPath: String?,
) {

    fun notation(): String? {
        val group = group ?: return null
        val ver = version?.takeUnless { it.isBlank() }
        return if (ver == null) "$group:$name" else "$group:$name:$ver"
    }

    fun matches(coordinates: Coordinates): Boolean {
        if (name != coordinates.name) {
            return false
        }

        if (projectPath != null) {
            return true
        }

        return group == coordinates.group
    }

    companion object {

        fun from(dependency: Dependency): ModuleRef? {
            val name = dependency.name
            if (name.isBlank()) {
                return null
            }

            val path = (dependency as? ProjectDependency)?.path
            return ModuleRef(dependency.group, name, dependency.version, path)
        }
    }
}
