package io.iridium4j.gradle

import io.iridium4j.gradle.resolve.RegistrarCollisionChecker
import org.gradle.api.GradleException
import org.gradle.api.internal.project.ProjectInternal
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.testfixtures.ProjectBuilder
import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream

class IridiumRegistrarCollisionTest {

    @Test
    fun appAndAuthorPluginsPassStableCodegenModuleOption() {
        for (pluginId in listOf("io.iridium4j", "io.iridium4j.component", "io.iridium4j.extension")) {
            val project = ProjectBuilder.builder().withName("sample-mod").build() as ProjectInternal
            project.group = "com.acme"
            project.repositories.mavenLocal()
            project.repositories.mavenCentral()
            project.pluginManager.apply(pluginId)
            project.evaluate()

            val compileJava = project.tasks.named("compileJava", JavaCompile::class.java).get()
            assertTrue(
                "-Airidium.codegen.module=com.acme:::sample-mod" in compileJava.options.compilerArgs,
                "Expected module arg for $pluginId, got: ${compileJava.options.compilerArgs}",
            )
        }
    }

    @Test
    fun appPluginPreservesExplicitCodegenModuleOption() {
        val project = ProjectBuilder.builder().withName("sample-mod").build() as ProjectInternal
        project.group = "com.acme"
        project.repositories.mavenLocal()
        project.repositories.mavenCentral()
        project.pluginManager.apply("io.iridium4j")
        project.tasks.withType(JavaCompile::class.java).configureEach {
            options.compilerArgs.add("-Airidium.codegen.module=user-defined")
        }
        project.evaluate()

        val moduleArgs = project.tasks.named("compileJava", JavaCompile::class.java).get()
            .options.compilerArgs.filter { it.startsWith("-Airidium.codegen.module=") }
        assertEquals(listOf("-Airidium.codegen.module=user-defined"), moduleArgs)
    }

    @Test
    fun checkerFailsOnDuplicateRegistrarOpenApiMetadataAndServiceProviderClasses(@TempDir tempDir: File) {
        val jar1 = createJar(
            tempDir.resolve("auth.jar"),
            mapOf(
                "com/acme/BeanRegistrarGenerated.class" to "cafe1",
                "com/acme/OpenApiMetadataGenerated.class" to "cafe2",
                "META-INF/services/io.iridium4j.core.bean.BeanRegistrar" to "com.acme.CustomProvider\n",
                "com/acme/CustomProvider.class" to "cafe3",
            ),
        )
        val jar2 = createJar(
            tempDir.resolve("api.jar"),
            mapOf(
                "com/acme/BeanRegistrarGenerated.class" to "cafe4",
                "com/acme/OpenApiMetadataGenerated.class" to "cafe5",
                "com/acme/CustomProvider.class" to "cafe6",
            ),
        )

        val ex = assertThrows(GradleException::class.java) {
            RegistrarCollisionChecker.verifyNoCollisions(listOf(jar1, jar2))
        }
        val msg = ex.message.orEmpty()
        assertTrue(msg.contains("com.acme.BeanRegistrarGenerated"), msg)
        assertTrue(msg.contains("com.acme.OpenApiMetadataGenerated"), msg)
        assertTrue(msg.contains("com.acme.CustomProvider"), msg)
        assertTrue(msg.contains("auth.jar"), msg)
        assertTrue(msg.contains("api.jar"), msg)
    }

    @Test
    fun checkerAllowsDistinctRegistrarClassesAndDeduplicatesSameDirectory(@TempDir tempDir: File) {
        val classesDir = tempDir.resolve("classes").apply { mkdirs() }
        val regFile = classesDir.resolve("com/acme/BeanRegistrarGenerated_11111111.class")
        regFile.parentFile.mkdirs()
        regFile.writeBytes(byteArrayOf(1, 2, 3))

        val jar = createJar(
            tempDir.resolve("other.jar"),
            mapOf(
                "com/acme/BeanRegistrarGenerated_22222222.class" to "cafe",
            ),
        )

        // Passing classesDir twice (as happens with classesDirs + runtimeClasspath) must not self-collide.
        RegistrarCollisionChecker.verifyNoCollisions(listOf(classesDir, classesDir, jar))
    }

    @Test
    fun shadowJarFailsWhenTwoJarsContainSameRegistrarGeneratedClass(@TempDir tempDir: File) {
        val repoDir = createStubRepo(tempDir)
        val authJar = createJar(
            tempDir.resolve("auth-module.jar"),
            mapOf("com/acme/BeanRegistrarGenerated.class" to "auth-bytes"),
        )
        val apiJar = createJar(
            tempDir.resolve("api-module.jar"),
            mapOf("com/acme/BeanRegistrarGenerated.class" to "api-bytes"),
        )

        val projectDir = tempDir.resolve("colliding-app").apply { mkdirs() }
        projectDir.resolve("settings.gradle.kts").writeText("rootProject.name = \"colliding-app\"\n")
        val jarList = listOf(authJar, apiJar)
            .joinToString(", ") { "file(\"${it.absolutePath.replace("\\", "/")}\")" }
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
                components { useDefaults.set(false) }
                extensions { useDefaults.set(false) }
                validation { enabled.set(false) }
                dev { hotReload.set(false) }
                test { enabled.set(false) }
            }

            dependencies {
                implementation(files($jarList))
            }
            """.trimIndent() + "\n",
        )

        val result = GradleRunner.create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withArguments("shadowJar", "--configuration-cache", "--console=plain", "--offline")
            .buildAndFail()

        assertTrue(result.output.contains("com.acme.BeanRegistrarGenerated"), result.output)
        assertTrue(result.output.contains("auth-module.jar"), result.output)
        assertTrue(result.output.contains("api-module.jar"), result.output)
    }

    private fun createStubRepo(tempDir: File): File {
        val repoDir = tempDir.resolve("repo").apply { mkdirs() }
        val platformDir = repoDir.resolve("io/iridium4j/iridium-platform/0.0.1-test").apply { mkdirs() }
        platformDir.resolve("iridium-platform-0.0.1-test.pom").writeText(
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <project xmlns="http://maven.apache.org/POM/4.0.0">
              <modelVersion>4.0.0</modelVersion>
              <groupId>io.iridium4j</groupId>
              <artifactId>iridium-platform</artifactId>
              <version>0.0.1-test</version>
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
        for ((g, a, v) in listOf(
            Triple("io.iridium4j", "iridium", "0.0.1-test"),
            Triple("io.iridium4j", "iridium-codegen", "0.0.1-test"),
            Triple("io.iridium4j", "iridium-core", "0.0.1-test"),
            Triple("io.iridium4j", "iridium-event", "0.0.1-test"),
            Triple("io.iridium4j", "iridium-web", "0.0.1-test"),
            Triple("io.iridium4j", "iridium-config", "0.0.1-test"),
            Triple("io.iridium4j", "iridium-validation", "0.0.1-test"),
            Triple("io.iridium4j", "iridium-serialization", "0.0.1-test"),
            Triple("io.iridium4j", "iridium-bean-graph", "0.0.1-test"),
            Triple("org.projectlombok", "lombok", "1.18.48"),
        )) {
            val dir = repoDir.resolve("${g.replace('.', '/')}/$a/$v").apply { mkdirs() }
            dir.resolve("$a-$v.pom").writeText(
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <project xmlns="http://maven.apache.org/POM/4.0.0">
                  <modelVersion>4.0.0</modelVersion>
                  <groupId>$g</groupId>
                  <artifactId>$a</artifactId>
                  <version>$v</version>
                </project>
                """.trimIndent() + "\n",
            )
            createJar(dir.resolve("$a-$v.jar"), mapOf("META-INF/MANIFEST.MF" to "Manifest-Version: 1.0\n"))
        }
        return repoDir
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
