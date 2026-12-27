package io.iridium4j.gradle

import org.gradle.api.internal.project.ProjectInternal
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class IridiumPluginLombokTest {

    private val expectedConfigs = listOf(
        "compileOnly",
        "annotationProcessor",
        "testCompileOnly",
        "testAnnotationProcessor",
    )

    @Test
    fun appPluginWiresLombokAndTestAnnotationProcessorPlatform() {
        val project = ProjectBuilder.builder().build() as ProjectInternal
        project.repositories.mavenLocal()
        project.repositories.mavenCentral()
        project.pluginManager.apply("io.iridium4j")
        project.evaluate()

        assertLombokWired(project)
    }

    @Test
    fun componentPluginWiresLombokAndTestAnnotationProcessorPlatform() {
        val project = ProjectBuilder.builder().build() as ProjectInternal
        project.pluginManager.apply("io.iridium4j.component")
        project.evaluate()

        assertLombokWired(project)
    }

    @Test
    fun extensionPluginWiresLombokAndTestAnnotationProcessorPlatform() {
        val project = ProjectBuilder.builder().build() as ProjectInternal
        project.pluginManager.apply("io.iridium4j.extension")
        project.evaluate()

        assertLombokWired(project)
    }

    @Test
    fun predeclaredLombokIsNotDuplicated() {
        val project = ProjectBuilder.builder().build() as ProjectInternal
        project.repositories.mavenLocal()
        project.repositories.mavenCentral()
        project.pluginManager.apply("io.iridium4j")
        for (configName in expectedConfigs) {
            project.dependencies.add(configName, "org.projectlombok:lombok:1.18.48")
        }
        project.evaluate()

        for (configName in expectedConfigs) {
            val matches = project.configurations.getByName(configName).dependencies.filter {
                it.group == "org.projectlombok" && it.name == "lombok"
            }
            assertEquals(1, matches.size, "Expected exactly one Lombok dependency on $configName")
        }
    }

    private fun assertLombokWired(project: ProjectInternal) {
        for (configName in expectedConfigs) {
            val matches = project.configurations.getByName(configName).dependencies.filter {
                it.group == "org.projectlombok" && it.name == "lombok"
            }
            assertEquals(1, matches.size, "Expected exactly one Lombok dependency on $configName")
        }

        val testApPlatform = project.configurations.getByName("testAnnotationProcessor").dependencies.any {
            it.group == "io.iridium4j" && it.name == "iridium-platform"
        }
        assertTrue(testApPlatform, "Expected iridium-platform on testAnnotationProcessor")

        for (runtimeConfig in listOf("implementation", "runtimeOnly")) {
            val hasLombok = project.configurations.getByName(runtimeConfig).dependencies.any {
                it.group == "org.projectlombok" && it.name == "lombok"
            }
            assertFalse(hasLombok, "Lombok must not be added to $runtimeConfig")
        }
    }
}
