package io.iridium4j.conventions

import org.gradle.api.artifacts.ProjectDependency
import org.gradle.api.internal.project.ProjectInternal
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class IridiumProcessorPluginTest {

    @Test
    fun wiresExternalCodegenAndTestScopeOutsideFrameworkBuild() {
        val project = ProjectBuilder.builder().withName("custom-processor").build() as ProjectInternal
        project.pluginManager.apply("iridium.processor")
        project.evaluate()

        for (configName in listOf(
            "compileOnly",
            "annotationProcessor",
            "testCompileOnly",
            "testImplementation",
            "testAnnotationProcessor",
        )) {
            val deps = project.configurations.getByName(configName).dependencies
            assertTrue(
                deps.any { it.group == "io.iridium4j" && it.name == "iridium-codegen" },
                "Expected iridium-codegen on $configName",
            )
            assertTrue(
                deps.any { it.group == "io.iridium4j" && it.name == "iridium-platform" },
                "Expected iridium-platform on $configName",
            )
        }

        val compileTestJava = project.tasks.named("compileTestJava", JavaCompile::class.java).get()
        assertTrue("-Airidium.codegen.scope=test" in compileTestJava.options.compilerArgs)
    }

    @Test
    fun wiresLocalFrameworkProjectDependenciesWithoutCycles() {
        val root = ProjectBuilder.builder().withName("iridium-framework").build()
        val codegen = ProjectBuilder.builder().withName("iridium-codegen").withParent(root).build() as ProjectInternal
        val core = ProjectBuilder.builder().withName("iridium-core").withParent(root).build() as ProjectInternal
        val config = ProjectBuilder.builder().withName("iridium-config").withParent(root).build() as ProjectInternal
        val sample = ProjectBuilder.builder().withName("iridium-sample").withParent(root).build() as ProjectInternal

        codegen.pluginManager.apply("java-library")
        core.pluginManager.apply("iridium.processor")
        config.pluginManager.apply("iridium.processor")
        config.dependencies.add("api", core)

        sample.pluginManager.apply("iridium.processor")
        sample.dependencies.add("api", core)
        sample.dependencies.add("implementation", config)

        core.evaluate()
        config.evaluate()
        sample.evaluate()

        val coreAp = core.configurations.getByName("annotationProcessor").dependencies
        assertTrue(coreAp.any { it is ProjectDependency && it.path == ":iridium-codegen" })
        assertFalse(coreAp.any { it is ProjectDependency && it.path == ":iridium-core" })

        val sampleAp = sample.configurations.getByName("annotationProcessor").dependencies
        val sampleTestAp = sample.configurations.getByName("testAnnotationProcessor").dependencies
        for (expectedPath in listOf(":iridium-codegen", ":iridium-core", ":iridium-config")) {
            assertTrue(
                sampleAp.any { it is ProjectDependency && it.path == expectedPath },
                "Expected $expectedPath on annotationProcessor",
            )
            assertTrue(
                sampleTestAp.any { it is ProjectDependency && it.path == expectedPath },
                "Expected $expectedPath on testAnnotationProcessor",
            )
        }
    }
}
