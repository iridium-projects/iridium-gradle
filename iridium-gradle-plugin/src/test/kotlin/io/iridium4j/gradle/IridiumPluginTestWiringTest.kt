package io.iridium4j.gradle

import io.iridium4j.gradle.dsl.IridiumExtension
import org.gradle.api.internal.project.ProjectInternal
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class IridiumPluginTestWiringTest {

    @Test
    fun wiresIridiumTestAndLauncherByDefaultWithoutMirroringProcessors() {
        val project = ProjectBuilder.builder().build() as ProjectInternal
        project.repositories.mavenLocal()
        project.repositories.mavenCentral()
        project.pluginManager.apply("io.iridium4j")
        project.evaluate()

        val testImpl = project.configurations.getByName("testImplementation").dependencies
        val testRuntime = project.configurations.getByName("testRuntimeOnly").dependencies
        val testCompileOnly = project.configurations.getByName("testCompileOnly").dependencies
        val testAp = project.configurations.getByName("testAnnotationProcessor").dependencies

        assertTrue(testImpl.any { it.group == "io.iridium4j" && it.name == "iridium-test" })
        assertTrue(testRuntime.any { it.group == "org.junit.platform" && it.name == "junit-platform-launcher" })
        assertFalse(testCompileOnly.any { it.group == "io.iridium4j" && it.name == "iridium-codegen" })
        assertFalse(testAp.any { it.group == "io.iridium4j" && it.name == "iridium-core" })
        assertFalse(testAp.any { it.group == "io.iridium4j" && it.name == "iridium-bean-graph" })

        val compileTestJava = project.tasks.named("compileTestJava", JavaCompile::class.java).get()
        assertFalse("-Airidium.codegen.scope=test" in compileTestJava.options.compilerArgs)
    }

    @Test
    fun disablingTestOmitsIridiumTest() {
        val project = ProjectBuilder.builder().build() as ProjectInternal
        project.repositories.mavenLocal()
        project.repositories.mavenCentral()
        project.pluginManager.apply("io.iridium4j")
        val ext = project.extensions.getByType(IridiumExtension::class.java)
        ext.test {
            enabled.set(false)
        }
        project.evaluate()

        val testImpl = project.configurations.getByName("testImplementation").dependencies
        assertFalse(testImpl.any { it.group == "io.iridium4j" && it.name == "iridium-test" })
    }

    @Test
    fun enablingMirrorProcessorsAddsFrameworkProcessorsExcludingBeanGraph() {
        val project = ProjectBuilder.builder().build() as ProjectInternal
        project.repositories.mavenLocal()
        project.repositories.mavenCentral()
        project.pluginManager.apply("io.iridium4j")
        val ext = project.extensions.getByType(IridiumExtension::class.java)
        ext.test {
            mirrorProcessors.set(true)
        }
        project.evaluate()

        val testCompileOnly = project.configurations.getByName("testCompileOnly").dependencies
        assertTrue(
            testCompileOnly.any { it.group == "io.iridium4j" && it.name == "iridium-codegen" },
            "Expected iridium-codegen on testCompileOnly",
        )

        val testAp = project.configurations.getByName("testAnnotationProcessor").dependencies
        for (name in listOf(
            "iridium-codegen",
            "iridium-core",
            "iridium-event",
            "iridium-web",
            "iridium-config",
            "iridium-validation",
            "iridium-serialization",
        )) {
            assertTrue(
                testAp.any { it.group == "io.iridium4j" && it.name == name },
                "Expected $name on testAnnotationProcessor",
            )
        }
        assertFalse(testAp.any { it.group == "io.iridium4j" && it.name == "iridium-bean-graph" })

        val compileTestJava = project.tasks.named("compileTestJava", JavaCompile::class.java).get()
        assertTrue("-Airidium.codegen.scope=test" in compileTestJava.options.compilerArgs)
    }
}
