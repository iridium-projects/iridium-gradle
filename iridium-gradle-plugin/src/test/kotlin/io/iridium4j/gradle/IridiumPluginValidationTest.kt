package io.iridium4j.gradle

import io.iridium4j.gradle.dsl.IridiumExtension
import io.iridium4j.gradle.task.IridiumValidateTask
import org.gradle.api.internal.project.ProjectInternal
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class IridiumPluginValidationTest {

    @Test
    fun validatorIsIsolatedFromRuntimeAndWiredWhenEnabled() {
        val project = ProjectBuilder.builder().build() as ProjectInternal
        project.repositories.mavenLocal()
        project.repositories.mavenCentral()
        project.pluginManager.apply("io.iridium4j")
        project.evaluate()

        val processorDeps = project.configurations.getByName("annotationProcessor").dependencies
        val toolDeps = project.configurations.getByName("iridiumBuildValidatorTool").dependencies
        val implDeps = project.configurations.getByName("implementation").dependencies
        val compileOnlyDeps = project.configurations.getByName("compileOnly").dependencies
        val runtimeOnlyDeps = project.configurations.getByName("runtimeOnly").dependencies

        assertFalse(processorDeps.any { it.name == "iridium-build-validator" })
        assertTrue(toolDeps.any { it.name == "iridium-build-validator" })
        assertFalse(implDeps.any { it.name == "iridium-build-validator" })
        assertFalse(compileOnlyDeps.any { it.name == "iridium-build-validator" })
        assertFalse(runtimeOnlyDeps.any { it.name == "iridium-build-validator" })

        val validateTask = project.tasks.findByName("iridiumValidate") as? IridiumValidateTask
        assertNotNull(validateTask)

        for (taskName in listOf("check", "assemble", "jar", "shadowJar")) {
            val task = project.tasks.getByName(taskName)
            assertTrue(
                task.dependsOn.any { it == validateTask || it.toString().contains("iridiumValidate") },
                "$taskName should depend on iridiumValidate when enabled",
            )
        }
    }

    @Test
    fun disablingValidationDetachesTaskDependencies() {
        val project = ProjectBuilder.builder().build() as ProjectInternal
        project.repositories.mavenLocal()
        project.repositories.mavenCentral()
        project.pluginManager.apply("io.iridium4j")
        val ext = project.extensions.getByType(IridiumExtension::class.java)
        ext.validation {
            enabled.set(false)
        }
        project.evaluate()

        val validateTask = project.tasks.getByName("iridiumValidate")
        for (taskName in listOf("check", "assemble", "jar", "shadowJar")) {
            val task = project.tasks.getByName(taskName)
            assertFalse(
                task.dependsOn.any { it == validateTask || it.toString().contains("iridiumValidate") },
                "$taskName should not depend on iridiumValidate when disabled",
            )
        }
    }
}
