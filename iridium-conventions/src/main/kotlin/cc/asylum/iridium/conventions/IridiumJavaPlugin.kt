package cc.asylum.iridium.conventions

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

        val lombok = "org.projectlombok:lombok:${ConventionVersions.LOMBOK}"
        project.dependencies.add("compileOnly", lombok)
        project.dependencies.add("annotationProcessor", lombok)
        project.dependencies.add("testCompileOnly", lombok)
        project.dependencies.add("testAnnotationProcessor", lombok)
    }
}
