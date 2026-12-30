package io.iridium4j.gradle.author

import io.iridium4j.gradle.model.Slots
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.api.internal.project.ProjectInternal
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AuthorPluginTest {

    @Test
    fun extensionPluginWiresValidationRequiresTestProcessorsAndSelfMirroring() {
        val project = ProjectBuilder.builder().withName("iridium-sample-ext").build() as ProjectInternal
        project.pluginManager.apply("io.iridium4j.extension")
        val spec = project.extensions.getByName("iridiumExtension") as AuthorSpec
        spec.requires.add(Slots.WEBSOCKET)
        spec.processors.add("com.acme:extra-processor:1.0.0")
        project.evaluate()

        val apiDeps = project.configurations.getByName("api").dependencies
        for (name in listOf(
            "iridium-core",
            "iridium-event",
            "iridium-config",
            "iridium-log",
            "iridium-web",
            "iridium-serialization",
            "iridium-validation",
            "iridium-ws",
        )) {
            assertTrue(apiDeps.any { it.group == "io.iridium4j" && it.name == name }, "Expected $name on api")
        }

        val testCompileOnly = project.configurations.getByName("testCompileOnly").dependencies
        assertTrue(testCompileOnly.any { it.group == "io.iridium4j" && it.name == "iridium-codegen" })

        val testAp = project.configurations.getByName("testAnnotationProcessor").dependencies
        for (name in listOf(
            "iridium-codegen",
            "iridium-core",
            "iridium-event",
            "iridium-config",
            "iridium-web",
            "iridium-serialization",
            "iridium-validation",
            "iridium-ws",
        )) {
            assertTrue(
                testAp.any { it.group == "io.iridium4j" && it.name == name },
                "Expected $name on testAnnotationProcessor",
            )
        }
        assertTrue(testAp.any { it.group == "com.acme" && it.name == "extra-processor" })
        assertTrue(
            testAp.any { it is ProjectDependency && it.path == project.path },
            "Expected self project on testAnnotationProcessor when mirrorProcessor=true",
        )

        val compileTestJava = project.tasks.named("compileTestJava", JavaCompile::class.java).get()
        assertTrue("-Airidium.codegen.scope=test" in compileTestJava.options.compilerArgs)
    }

    @Test
    fun componentPluginRespectsMirrorProcessorFalseAndProvidesSlot() {
        val project = ProjectBuilder.builder().withName("iridium-custom-ws").build() as ProjectInternal
        project.pluginManager.apply("io.iridium4j.component")
        val spec = project.extensions.getByName("iridiumComponent") as AuthorSpec
        spec.provides.set(Slots.WEBSOCKET)
        project.evaluate()

        val apiDeps = project.configurations.getByName("api").dependencies
        assertTrue(apiDeps.any { it.group == "io.iridium4j" && it.name == "iridium-ws" })
        assertFalse(apiDeps.any { it.group == "io.iridium4j" && it.name == "iridium-web" })

        val testAp = project.configurations.getByName("testAnnotationProcessor").dependencies
        assertTrue(testAp.any { it.group == "io.iridium4j" && it.name == "iridium-ws" })
        assertFalse(
            testAp.any { it is ProjectDependency && it.path == project.path },
            "Component defaults mirrorProcessor=false and should not self-mirror",
        )
    }
}
