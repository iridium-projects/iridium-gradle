package io.iridium4j.conventions

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.jvm.toolchain.JavaLanguageVersion

class IridiumJavaPlugin : Plugin<Project> {

    override fun apply(project: Project) {
        project.pluginManager.apply("java-library")

        project.extensions.getByType(JavaPluginExtension::class.java).apply {
            toolchain.languageVersion.set(JavaLanguageVersion.of(25))
        }

        project.tasks.withType(JavaCompile::class.java).configureEach {
            options.encoding = "UTF-8"
            if ("-parameters" !in options.compilerArgs) {
                options.compilerArgs.add("-parameters")
            }
        }

        project.afterEvaluate {
            val moduleArg = "-Airidium.codegen.module=${project.group}:${project.path}:${project.name}"
            project.tasks.withType(JavaCompile::class.java).configureEach {
                if (options.compilerArgs.none { it.startsWith("-Airidium.codegen.module=") }) {
                    options.compilerArgs.add(moduleArg)
                }
            }
        }

        LombokSupport.applyTo(project)
    }
}
