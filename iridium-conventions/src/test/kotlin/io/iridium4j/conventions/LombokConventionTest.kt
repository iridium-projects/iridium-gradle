package io.iridium4j.conventions

import org.gradle.api.internal.project.ProjectInternal
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.testfixtures.ProjectBuilder
import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class LombokConventionTest {

    @Test
    fun iridiumJavaPluginAddsLombokToCompileAndProcessorConfigurationsWithoutDuplication() {
        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply("iridium.java")

        val expectedConfigs = listOf("compileOnly", "annotationProcessor", "testCompileOnly", "testAnnotationProcessor")
        for (configName in expectedConfigs) {
            val matches = project.configurations.getByName(configName).dependencies.filter {
                it.group == "org.projectlombok" && it.name == "lombok"
            }
            assertEquals(1, matches.size, "Expected exactly one Lombok dependency on $configName")
            assertEquals(ConventionVersions.LOMBOK, matches.single().version)
        }

        for (runtimeConfig in listOf("implementation", "runtimeOnly")) {
            val hasLombok = project.configurations.getByName(runtimeConfig).dependencies.any {
                it.group == "org.projectlombok" && it.name == "lombok"
            }
            assertFalse(hasLombok, "Lombok must not be added to $runtimeConfig")
        }

        // Re-applying LombokSupport should remain idempotent.
        LombokSupport.applyTo(project)
        for (configName in expectedConfigs) {
            val matches = project.configurations.getByName(configName).dependencies.filter {
                it.group == "org.projectlombok" && it.name == "lombok"
            }
            assertEquals(1, matches.size, "Re-applying LombokSupport must not duplicate Lombok on $configName")
        }
    }

    @Test
    fun iridiumJavaPluginRespectsExistingLombokDeclaration() {
        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply("java")
        project.dependencies.add("compileOnly", "org.projectlombok:lombok:1.18.30")
        project.dependencies.add("annotationProcessor", "org.projectlombok:lombok:1.18.30")

        project.pluginManager.apply("iridium.java")

        val compileMatches = project.configurations.getByName("compileOnly").dependencies.filter {
            it.group == "org.projectlombok" && it.name == "lombok"
        }
        assertEquals(1, compileMatches.size)
        assertEquals("1.18.30", compileMatches.single().version)

        val testMatches = project.configurations.getByName("testAnnotationProcessor").dependencies.filter {
            it.group == "org.projectlombok" && it.name == "lombok"
        }
        assertEquals(1, testMatches.size)
        assertEquals(ConventionVersions.LOMBOK, testMatches.single().version)
    }

    @Test
    fun iridiumJavaPluginAddsStableCodegenModuleOptionWithoutOverridingCustomValue() {
        val project = ProjectBuilder.builder().withName("billing-api").build() as ProjectInternal
        project.group = "com.acme"
        project.pluginManager.apply("iridium.java")
        project.evaluate()

        val compileJava = project.tasks.named("compileJava", JavaCompile::class.java).get()
        assertTrue(
            "-Airidium.codegen.module=com.acme:::billing-api" in compileJava.options.compilerArgs,
            "Expected stable codegen module arg, got: ${compileJava.options.compilerArgs}",
        )

        val customProject = ProjectBuilder.builder().withName("custom-api").build() as ProjectInternal
        customProject.group = "com.acme"
        customProject.pluginManager.apply("iridium.java")
        customProject.tasks.withType(JavaCompile::class.java).configureEach {
            options.compilerArgs.add("-Airidium.codegen.module=explicit-id")
        }
        customProject.evaluate()

        val customArgs = customProject.tasks.named("compileJava", JavaCompile::class.java).get()
            .options.compilerArgs.filter { it.startsWith("-Airidium.codegen.module=") }
        assertEquals(listOf("-Airidium.codegen.module=explicit-id"), customArgs)
    }

    @Test
    fun iridiumSettingsPluginAddsLombokToPlainJavaProject(@TempDir projectDir: File) {
        projectDir.resolve("settings.gradle.kts").writeText(
            """
            plugins {
                id("iridium.settings") apply false
            }

            dependencyResolutionManagement {
                versionCatalogs {
                    create("iridiumLibs") {}
                }
            }

            apply(plugin = "iridium.settings")

            rootProject.name = "plain-java-app"
            """.trimIndent() + "\n",
        )

        projectDir.resolve("build.gradle.kts").writeText(
            """
            plugins {
                id("java")
            }

            tasks.register("printDeps") {
                doLast {
                    for (name in listOf(
                        "compileOnly",
                        "annotationProcessor",
                        "testCompileOnly",
                        "testAnnotationProcessor",
                        "implementation",
                        "runtimeOnly",
                    )) {
                        val deps = configurations.getByName(name).dependencies
                            .joinToString(",") { "${'$'}{it.group}:${'$'}{it.name}:${'$'}{it.version}" }
                        println("CONFIG:${'$'}name=${'$'}deps")
                    }
                }
            }
            """.trimIndent() + "\n",
        )

        val result = GradleRunner.create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withArguments("printDeps", "--console=plain", "--offline")
            .build()

        val output = result.output
        val expectedLombok = "org.projectlombok:lombok:${ConventionVersions.LOMBOK}"
        for (configName in listOf("compileOnly", "annotationProcessor", "testCompileOnly", "testAnnotationProcessor")) {
            assertTrue(
                output.contains("CONFIG:$configName=$expectedLombok"),
                "Expected $expectedLombok on $configName, output was:\n$output",
            )
        }
        for (runtimeConfig in listOf("implementation", "runtimeOnly")) {
            assertTrue(
                output.contains("CONFIG:$runtimeConfig=\n") || output.lines().any {
                    it == "CONFIG:$runtimeConfig="
                },
                "Expected no dependencies on $runtimeConfig, output was:\n$output",
            )
        }
    }
}
