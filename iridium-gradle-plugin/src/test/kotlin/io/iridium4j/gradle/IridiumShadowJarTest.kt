package io.iridium4j.gradle

import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import java.util.zip.ZipFile

class IridiumShadowJarTest {

    @Test
    fun appLog4j2XmlOverridesDependencyAndServiceFilesStillMerge(@TempDir tempDir: File) {
        val repoDir = createStubRepo(tempDir)
        val dep1 = createJar(
            tempDir.resolve("dep1.jar"),
            mapOf(
                "log4j2.xml" to "<Configuration name=\"framework-default\"/>\n",
                "META-INF/services/com.example.TestService" to "com.example.Dep1ServiceImpl\n",
            ),
        )
        val dep2 = createJar(
            tempDir.resolve("dep2.jar"),
            mapOf(
                "META-INF/services/com.example.TestService" to "com.example.Dep2ServiceImpl\n",
            ),
        )

        val projectDir = setupAppProject(tempDir.resolve("app-with-log4j"), repoDir, listOf(dep1, dep2))
        val appResources = projectDir.resolve("src/main/resources").apply { mkdirs() }
        appResources.resolve("log4j2.xml").writeText("<Configuration name=\"app-custom\"/>\n")
        appResources.resolve("META-INF/services").apply { mkdirs() }
            .resolve("com.example.TestService")
            .writeText("com.example.AppServiceImpl\n")

        GradleRunner.create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withArguments("shadowJar", "--console=plain", "--offline")
            .build()

        val fatJar = projectDir.resolve("build/libs/sample-app.jar")
        assertTrue(fatJar.isFile, "Expected fat JAR at $fatJar")

        ZipFile(fatJar).use { zip ->
            val allEntries = zip.entries().toList()

            val logEntries = allEntries.filter { it.name == "log4j2.xml" }
            assertEquals(1, logEntries.size, "Expected single log4j2.xml entry in fat JAR")
            val logContent = zip.getInputStream(logEntries.single()).bufferedReader().readText()
            assertEquals("<Configuration name=\"app-custom\"/>\n", logContent)

            val serviceEntries = allEntries.filter { it.name == "META-INF/services/com.example.TestService" }
            assertEquals(1, serviceEntries.size, "Expected merged single service file entry")
            val serviceLines = zip.getInputStream(serviceEntries.single())
                .bufferedReader()
                .readLines()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()
            assertEquals(
                setOf(
                    "com.example.AppServiceImpl",
                    "com.example.Dep1ServiceImpl",
                    "com.example.Dep2ServiceImpl",
                ),
                serviceLines,
            )
        }
    }

    @Test
    fun dependencyLog4j2XmlIsPreservedWhenAppHasNone(@TempDir tempDir: File) {
        val repoDir = createStubRepo(tempDir)
        val dep1 = createJar(
            tempDir.resolve("dep1.jar"),
            mapOf(
                "log4j2.xml" to "<Configuration name=\"framework-default\"/>\n",
                "META-INF/services/com.example.TestService" to "com.example.Dep1ServiceImpl\n",
            ),
        )
        val dep2 = createJar(
            tempDir.resolve("dep2.jar"),
            mapOf(
                "META-INF/services/com.example.TestService" to "com.example.Dep2ServiceImpl\n",
            ),
        )

        val projectDir = setupAppProject(tempDir.resolve("app-no-log4j"), repoDir, listOf(dep1, dep2))

        GradleRunner.create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withArguments("shadowJar", "--console=plain", "--offline")
            .build()

        val fatJar = projectDir.resolve("build/libs/sample-app.jar")
        assertTrue(fatJar.isFile, "Expected fat JAR at $fatJar")

        ZipFile(fatJar).use { zip ->
            val allEntries = zip.entries().toList()

            val logEntries = allEntries.filter { it.name == "log4j2.xml" }
            assertEquals(1, logEntries.size, "Expected dependency log4j2.xml to be preserved")
            val logContent = zip.getInputStream(logEntries.single()).bufferedReader().readText()
            assertEquals("<Configuration name=\"framework-default\"/>\n", logContent)

            val serviceEntries = allEntries.filter { it.name == "META-INF/services/com.example.TestService" }
            assertEquals(1, serviceEntries.size, "Expected merged service file")
            val serviceLines = zip.getInputStream(serviceEntries.single())
                .bufferedReader()
                .readLines()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()
            assertEquals(
                setOf(
                    "com.example.Dep1ServiceImpl",
                    "com.example.Dep2ServiceImpl",
                ),
                serviceLines,
            )
        }
    }

    private fun setupAppProject(projectDir: File, repoDir: File, extraJars: List<File>): File {
        projectDir.mkdirs()
        projectDir.resolve("settings.gradle.kts").writeText("rootProject.name = \"sample-app\"\n")
        val jarEntries = extraJars.joinToString(", ") { "file(\"${it.absolutePath.replace("\\", "/")}\")" }
        projectDir.resolve("build.gradle.kts").writeText(
            """
            plugins {
                id("io.iridium4j")
            }

            repositories {
                maven {
                    url = uri("${repoDir.toURI()}")
                }
            }

            iridium {
                version.set("0.0.1-test")
                platformVersion.set("0.0.1-test")
                components {
                    useDefaults.set(false)
                }
                extensions {
                    useDefaults.set(false)
                }
                validation {
                    enabled.set(false)
                }
                dev {
                    hotReload.set(false)
                }
                test {
                    enabled.set(false)
                }
            }

            dependencies {
                implementation(files($jarEntries))
            }
            """.trimIndent() + "\n",
        )
        return projectDir
    }

    private fun createStubRepo(tempDir: File): File {
        val repoDir = tempDir.resolve("repo").apply { mkdirs() }
        publishPlatformPom(repoDir, "io.iridium4j", "iridium-platform", "0.0.1-test")
        publishJarArtifact(repoDir, "io.iridium4j", "iridium", "0.0.1-test")
        publishJarArtifact(repoDir, "io.iridium4j", "iridium-codegen", "0.0.1-test")
        publishJarArtifact(repoDir, "org.projectlombok", "lombok", "1.18.48")
        return repoDir
    }

    private fun publishPlatformPom(repoDir: File, group: String, artifact: String, version: String) {
        val dir = repoDir.resolve("${group.replace('.', '/')}/$artifact/$version")
        dir.mkdirs()
        dir.resolve("$artifact-$version.pom").writeText(
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <project xmlns="http://maven.apache.org/POM/4.0.0">
              <modelVersion>4.0.0</modelVersion>
              <groupId>$group</groupId>
              <artifactId>$artifact</artifactId>
              <version>$version</version>
              <packaging>pom</packaging>
              <dependencyManagement>
                <dependencies>
                  <dependency>
                    <groupId>org.projectlombok</groupId>
                    <artifactId>lombok</artifactId>
                    <version>1.18.48</version>
                  </dependency>
                </dependencies>
              </dependencyManagement>
            </project>
            """.trimIndent() + "\n",
        )
    }

    private fun publishPom(
        repoDir: File,
        group: String,
        artifact: String,
        version: String,
        packaging: String = "jar",
    ) {
        val dir = repoDir.resolve("${group.replace('.', '/')}/$artifact/$version")
        dir.mkdirs()
        dir.resolve("$artifact-$version.pom").writeText(
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <project xmlns="http://maven.apache.org/POM/4.0.0">
              <modelVersion>4.0.0</modelVersion>
              <groupId>$group</groupId>
              <artifactId>$artifact</artifactId>
              <version>$version</version>
              <packaging>$packaging</packaging>
            </project>
            """.trimIndent() + "\n",
        )
    }

    private fun publishJarArtifact(repoDir: File, group: String, artifact: String, version: String) {
        publishPom(repoDir, group, artifact, version, packaging = "jar")
        val dir = repoDir.resolve("${group.replace('.', '/')}/$artifact/$version")
        createJar(
            dir.resolve("$artifact-$version.jar"),
            mapOf("META-INF/MANIFEST.MF" to "Manifest-Version: 1.0\n"),
        )
    }

    private fun createJar(target: File, entries: Map<String, String>): File {
        target.parentFile?.mkdirs()
        JarOutputStream(target.outputStream()).use { jar ->
            for ((path, content) in entries) {
                jar.putNextEntry(JarEntry(path))
                jar.write(content.toByteArray())
                jar.closeEntry()
            }
        }
        return target
    }
}
