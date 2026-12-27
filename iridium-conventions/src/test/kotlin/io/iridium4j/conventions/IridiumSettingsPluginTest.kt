package io.iridium4j.conventions

import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream

class IridiumSettingsPluginTest {

    @Test
    fun preservesCustomRepositoryOrderAheadOfMavenCentral(@TempDir projectDir: File) {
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

            dependencyResolutionManagement {
                repositories {
                    maven {
                        name = "customCorp"
                        url = uri("https://corp.example/maven")
                    }
                    mavenCentral()
                }
            }

            gradle.settingsEvaluated {
                val repoNames = dependencyResolutionManagement.repositories.joinToString(",") { it.name }
                println("REPOS:${'$'}repoNames")
                println("MODE:${'$'}{dependencyResolutionManagement.repositoriesMode.get()}")
            }

            rootProject.name = "custom-repos-app"
            """.trimIndent() + "\n",
        )
        projectDir.resolve("build.gradle.kts").writeText("")

        val result = GradleRunner.create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withEnvironment(System.getenv() - "CI")
            .withArguments("help", "--console=plain", "--offline")
            .build()

        val reposLine = result.output.lines().first { it.startsWith("REPOS:") }
        assertEquals("REPOS:customCorp,MavenRepo,MavenLocal", reposLine)
        assertTrue(result.output.contains("MODE:PREFER_SETTINGS"))
    }

    @Test
    fun disablesMavenLocalWhenIridiumLocalPropertyIsFalse(@TempDir projectDir: File) {
        writeMinimalSettings(projectDir)

        val result = GradleRunner.create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withEnvironment(System.getenv() - "CI")
            .withArguments("help", "-Piridium.local=false", "--console=plain", "--offline")
            .build()

        val reposLine = result.output.lines().first { it.startsWith("REPOS:") }
        assertEquals("REPOS:MavenRepo", reposLine)
    }

    @Test
    fun disablesMavenLocalWhenCiEnvironmentVariableIsTrue(@TempDir projectDir: File) {
        writeMinimalSettings(projectDir)

        val result = GradleRunner.create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withEnvironment(System.getenv() + ("CI" to "true"))
            .withArguments("help", "--console=plain", "--offline")
            .build()

        val reposLine = result.output.lines().first { it.startsWith("REPOS:") }
        assertEquals("REPOS:MavenRepo", reposLine)
    }

    @Test
    fun scopesMavenLocalToIridiumGroupsAndOptionalExtraGroups(@TempDir tempDir: File) {
        val m2Repo = tempDir.resolve("m2").apply { mkdirs() }
        publishDummyArtifact(m2Repo, "io.iridium4j", "scoped-test-lib", "1.0.0")
        publishDummyArtifact(m2Repo, "iridium.sample", "iridium-subgroup-lib", "1.0.0")
        publishDummyArtifact(m2Repo, "com.example.extra", "extra-group-lib", "1.0.0")
        publishDummyArtifact(m2Repo, "com.untrusted.thirdparty", "poisoned-lib", "1.0.0")

        val projectDir = tempDir.resolve("project").apply { mkdirs() }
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

            rootProject.name = "scoped-m2-app"
            """.trimIndent() + "\n",
        )
        projectDir.resolve("build.gradle.kts").writeText(
            """
            val checkIridium by configurations.creating
            val checkSubgroup by configurations.creating
            val checkExtra by configurations.creating
            val checkUntrusted by configurations.creating

            dependencies {
                checkIridium("io.iridium4j:scoped-test-lib:1.0.0")
                checkSubgroup("iridium.sample:iridium-subgroup-lib:1.0.0")
                checkExtra("com.example.extra:extra-group-lib:1.0.0")
                checkUntrusted("com.untrusted.thirdparty:poisoned-lib:1.0.0")
            }

            tasks.register("checkResolution") {
                doLast {
                    for ((label, cfg) in listOf(
                        "IRIDIUM" to checkIridium,
                        "SUBGROUP" to checkSubgroup,
                        "EXTRA" to checkExtra,
                        "UNTRUSTED" to checkUntrusted,
                    )) {
                        val resolved = runCatching { cfg.resolve().map { it.name } }.isSuccess
                        println("RESOLVED:${'$'}label=${'$'}resolved")
                    }
                }
            }
            """.trimIndent() + "\n",
        )

        val defaultResult = GradleRunner.create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withEnvironment(System.getenv() - "CI")
            .withArguments(
                "checkResolution",
                "-Dmaven.repo.local=${m2Repo.absolutePath}",
                "--console=plain",
                "--offline",
            )
            .build()

        assertTrue(defaultResult.output.contains("RESOLVED:IRIDIUM=true"), defaultResult.output)
        assertTrue(defaultResult.output.contains("RESOLVED:SUBGROUP=true"), defaultResult.output)
        assertTrue(defaultResult.output.contains("RESOLVED:EXTRA=false"), defaultResult.output)
        assertTrue(defaultResult.output.contains("RESOLVED:UNTRUSTED=false"), defaultResult.output)

        val extraResult = GradleRunner.create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withEnvironment(System.getenv() - "CI")
            .withArguments(
                "checkResolution",
                "-Dmaven.repo.local=${m2Repo.absolutePath}",
                "-Piridium.local.groups=com.example.extra",
                "--console=plain",
                "--offline",
            )
            .build()

        assertTrue(extraResult.output.contains("RESOLVED:EXTRA=true"), extraResult.output)
        assertTrue(extraResult.output.contains("RESOLVED:UNTRUSTED=false"), extraResult.output)
        assertFalse(extraResult.output.contains("RESOLVED:UNTRUSTED=true"), extraResult.output)
    }

    private fun writeMinimalSettings(projectDir: File) {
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

            gradle.settingsEvaluated {
                val repoNames = dependencyResolutionManagement.repositories.joinToString(",") { it.name }
                println("REPOS:${'$'}repoNames")
            }

            rootProject.name = "minimal-settings-app"
            """.trimIndent() + "\n",
        )
        projectDir.resolve("build.gradle.kts").writeText("")
    }

    private fun publishDummyArtifact(m2Repo: File, group: String, artifact: String, version: String) {
        val dir = m2Repo.resolve("${group.replace('.', '/')}/$artifact/$version")
        dir.mkdirs()
        dir.resolve("$artifact-$version.pom").writeText(
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <project xmlns="http://maven.apache.org/POM/4.0.0">
              <modelVersion>4.0.0</modelVersion>
              <groupId>$group</groupId>
              <artifactId>$artifact</artifactId>
              <version>$version</version>
            </project>
            """.trimIndent() + "\n",
        )
        val jarFile = dir.resolve("$artifact-$version.jar")
        JarOutputStream(jarFile.outputStream()).use { jar ->
            jar.putNextEntry(JarEntry("META-INF/MANIFEST.MF"))
            jar.write("Manifest-Version: 1.0\n".toByteArray())
            jar.closeEntry()
        }
    }
}
