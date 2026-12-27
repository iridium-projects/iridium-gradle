package io.iridium4j.gradle

import org.gradle.api.internal.project.ProjectInternal
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class IridiumPluginRepositoriesTest {

    @Test
    fun appPluginDoesNotPopulateProjectRepositories() {
        val project = ProjectBuilder.builder().build() as ProjectInternal
        project.pluginManager.apply("io.iridium4j")

        assertTrue(
            project.repositories.isEmpty(),
            "io.iridium4j must not add repositories automatically, found: ${project.repositories.map { it.name }}",
        )
    }

    @Test
    fun appPluginPreservesCustomRepositoryOrder(@TempDir customRepoDir: File) {
        val project = ProjectBuilder.builder().build() as ProjectInternal
        project.repositories.maven {
            name = "customCorp"
            url = customRepoDir.toURI()
        }
        project.repositories.mavenLocal()
        project.repositories.mavenCentral()

        project.pluginManager.apply("io.iridium4j")
        project.evaluate()

        assertEquals(
            listOf("customCorp", "MavenLocal", "MavenRepo"),
            project.repositories.map { it.name },
        )
    }
}
