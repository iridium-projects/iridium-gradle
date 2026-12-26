package io.iridium4j.conventions

import org.gradle.api.Project

internal object LombokSupport {

    private const val GROUP = "org.projectlombok"
    private const val NAME = "lombok"

    private val CONFIGURATIONS = listOf(
        "compileOnly",
        "annotationProcessor",
        "testCompileOnly",
        "testAnnotationProcessor",
    )

    fun applyTo(project: Project) {
        val notation = "$GROUP:$NAME:${ConventionVersions.LOMBOK}"
        for (configurationName in CONFIGURATIONS) {
            val configuration = project.configurations.findByName(configurationName) ?: continue
            val alreadyDeclared = configuration.dependencies.any {
                it.group == GROUP && it.name == NAME
            }
            if (!alreadyDeclared) {
                project.dependencies.add(configurationName, notation)
            }
        }
    }
}
