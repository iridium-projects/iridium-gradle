package io.iridium4j.conventions

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.api.tasks.compile.JavaCompile

class IridiumProcessorPlugin : Plugin<Project> {

    private companion object {
        const val GROUP = "io.iridium4j"
        const val CODEGEN_NAME = "iridium-codegen"
        const val CORE_NAME = "iridium-core"
        const val CONFIG_NAME = "iridium-config"
        const val PLATFORM_NAME = "iridium-platform"
        const val CODEGEN_PATH = ":iridium-codegen"
        const val CORE_PATH = ":iridium-core"
        const val CONFIG_PATH = ":iridium-config"
        const val TEST_SCOPE_ARG = "-Airidium.codegen.scope=test"

        val CODEGEN_CONFIGS = listOf(
            "compileOnly",
            "annotationProcessor",
            "testCompileOnly",
            "testImplementation",
            "testAnnotationProcessor",
        )

        val PROCESSOR_CONFIGS = listOf(
            "annotationProcessor",
            "testAnnotationProcessor",
        )

        val RUNTIME_DECL_CONFIGS = listOf("api", "implementation")
    }

    override fun apply(project: Project) {
        project.pluginManager.apply("iridium.java")

        project.afterEvaluate {
            wireDependencies(project)
            configureTestScope(project)
        }
    }

    private fun wireDependencies(project: Project) {
        val codegenProject = project.findProject(CODEGEN_PATH)
        if (codegenProject != null) {
            if (project.path != CODEGEN_PATH) {
                for (configName in CODEGEN_CONFIGS) {
                    addProjectIfAbsent(project, configName, CODEGEN_PATH, CODEGEN_NAME)
                }
            }
            if (project.path != CORE_PATH && project.findProject(CORE_PATH) != null && dependsOn(project, CORE_PATH, CORE_NAME)) {
                for (configName in PROCESSOR_CONFIGS) {
                    addProjectIfAbsent(project, configName, CORE_PATH, CORE_NAME)
                }
            }
            if (project.path != CONFIG_PATH && project.findProject(CONFIG_PATH) != null && dependsOn(project, CONFIG_PATH, CONFIG_NAME)) {
                for (configName in PROCESSOR_CONFIGS) {
                    addProjectIfAbsent(project, configName, CONFIG_PATH, CONFIG_NAME)
                }
            }
            return
        }

        val platform = project.dependencies.platform("$GROUP:$PLATFORM_NAME:${ConventionVersions.IRIDIUM_GRADLE}")
        for (configName in CODEGEN_CONFIGS) {
            if (!hasDependency(project, configName, null, PLATFORM_NAME)) {
                project.dependencies.add(configName, platform)
            }
            if (!hasDependency(project, configName, null, CODEGEN_NAME)) {
                project.dependencies.add(configName, "$GROUP:$CODEGEN_NAME:${ConventionVersions.IRIDIUM}")
            }
        }
    }

    private fun configureTestScope(project: Project) {
        project.tasks.findByName("compileTestJava")?.let { task ->
            if (task is JavaCompile && TEST_SCOPE_ARG !in task.options.compilerArgs) {
                task.options.compilerArgs.add(TEST_SCOPE_ARG)
            }
        }
    }

    private fun addProjectIfAbsent(
        project: Project,
        configName: String,
        targetPath: String,
        targetName: String,
    ) {
        if (!hasDependency(project, configName, targetPath, targetName)) {
            project.dependencies.add(configName, project.project(targetPath))
        }
    }

    private fun dependsOn(project: Project, targetPath: String, targetName: String): Boolean {
        return RUNTIME_DECL_CONFIGS.any { configName ->
            hasDependency(project, configName, targetPath, targetName)
        }
    }

    private fun hasDependency(
        project: Project,
        configName: String,
        targetPath: String?,
        targetName: String,
    ): Boolean {
        val config = project.configurations.findByName(configName) ?: return false
        return config.dependencies.any { dep ->
            if (targetPath != null && dep is ProjectDependency) {
                return@any dep.path == targetPath
            }
            dep.group == GROUP && dep.name == targetName
        }
    }
}
