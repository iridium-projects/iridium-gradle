package io.iridium4j.gradle.resolve

import io.iridium4j.gradle.model.Coordinates
import io.iridium4j.gradle.model.Descriptor
import io.iridium4j.gradle.model.Kind
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WiringTest {

    @Test
    fun mirrorsModuleDescriptorsWithMirrorProcessorOntoMainAndTestAnnotationProcessor() {
        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply("java")

        val securityModule = Descriptor(
            kind = Kind.MODULE,
            coordinates = Coordinates("io.iridium4j", "iridium-security", "27.0.0"),
            provides = null,
            processors = emptyList(),
            mirrorProcessor = true,
            runtime = false,
        )
        val cacheModule = Descriptor(
            kind = Kind.MODULE,
            coordinates = Coordinates("io.iridium4j", "iridium-cache", "27.0.0"),
            provides = null,
            processors = emptyList(),
            mirrorProcessor = false,
            runtime = false,
        )

        val selection = Selection(
            components = emptyList(),
            extensions = emptyList(),
            modules = listOf(securityModule, cacheModule),
        )

        Wiring.apply(project, selection, mirrorTestProcessors = true)

        val ap = project.configurations.getByName("annotationProcessor").dependencies
        val testAp = project.configurations.getByName("testAnnotationProcessor").dependencies
        assertTrue(ap.any { it.group == "io.iridium4j" && it.name == "iridium-security" })
        assertTrue(testAp.any { it.group == "io.iridium4j" && it.name == "iridium-security" })
        assertFalse(ap.any { it.group == "io.iridium4j" && it.name == "iridium-cache" })
        assertFalse(testAp.any { it.group == "io.iridium4j" && it.name == "iridium-cache" })
    }
}
