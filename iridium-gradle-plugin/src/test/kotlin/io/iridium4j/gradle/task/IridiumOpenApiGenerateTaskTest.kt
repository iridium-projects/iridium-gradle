package io.iridium4j.gradle.task

import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Files
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import javax.tools.ToolProvider

class IridiumOpenApiGenerateTaskTest {

    @Test
    fun preservesHandWrittenFilesAndCleansStaleGeneratedFiles(@TempDir tempDir: File) {
        val generatorJar = buildFakeGeneratorJar(tempDir)
        val projectDir = setupProject(tempDir.resolve("preserve-project"), generatorJar)
        val outputDir = projectDir.resolve("src/generated/openapi").apply { mkdirs() }

        val handWritten = outputDir.resolve("com/example/HandWritten.java")
        handWritten.parentFile.mkdirs()
        handWritten.writeText("package com.example;\npublic class HandWritten {}\n")

        val staleGenerated = outputDir.resolve("com/example/old/StaleApi.java")
        staleGenerated.parentFile.mkdirs()
        staleGenerated.writeText(
            """
            package com.example.old;
            @Generated(author = "iridium-openapi-generator", version = "1.0")
            public interface StaleApi {}
            """.trimIndent() + "\n",
        )

        projectDir.resolve("spec.yaml").writeText("GENERATE:com/example/api/UsersApi.java\n")
        runTask(projectDir, "runOpenApi")

        assertTrue(handWritten.isFile, "Hand-written file must survive generation")
        assertEquals("package com.example;\npublic class HandWritten {}\n", handWritten.readText())
        assertFalse(staleGenerated.exists(), "Stale generated file must be removed")
        assertFalse(outputDir.resolve("com/example/old").exists(), "Empty directory left by stale file must be pruned")
        assertTrue(outputDir.resolve("com/example/api/UsersApi.java").isFile)
        assertEquals(
            listOf("com/example/api/UsersApi.java"),
            outputDir.resolve(IridiumOpenApiGenerateTask.MANIFEST_FILE).readLines(),
        )

        // Second run replaces UsersApi with OrdersApi and deletes stale manifest-tracked UsersApi.
        projectDir.resolve("spec.yaml").writeText("GENERATE:com/example/api/OrdersApi.java\n")
        runTask(projectDir, "runOpenApi")

        assertTrue(handWritten.isFile, "Hand-written file must survive subsequent runs")
        assertFalse(outputDir.resolve("com/example/api/UsersApi.java").exists(), "Previous generated file must be removed")
        assertTrue(outputDir.resolve("com/example/api/OrdersApi.java").isFile)
        assertEquals(
            listOf("com/example/api/OrdersApi.java"),
            outputDir.resolve(IridiumOpenApiGenerateTask.MANIFEST_FILE).readLines(),
        )
    }

    @Test
    fun refusesToOverwriteCollidingHandWrittenFile(@TempDir tempDir: File) {
        val generatorJar = buildFakeGeneratorJar(tempDir)
        val projectDir = setupProject(tempDir.resolve("collision-project"), generatorJar)
        val outputDir = projectDir.resolve("src/generated/openapi").apply { mkdirs() }

        val colliding = outputDir.resolve("com/example/api/UsersApi.java")
        colliding.parentFile.mkdirs()
        val originalContent = "package com.example.api;\npublic interface UsersApi { /* custom */ }\n"
        colliding.writeText(originalContent)

        projectDir.resolve("spec.yaml").writeText("GENERATE:com/example/api/UsersApi.java\n")
        val result = GradleRunner.create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withArguments("runOpenApi", "--console=plain", "--offline")
            .buildAndFail()

        assertTrue(
            result.output.contains("Refusing to overwrite non-generated file"),
            "Expected collision error, output was:\n${result.output}",
        )
        assertEquals(originalContent, colliding.readText(), "Hand-written file must remain unmodified")
    }

    @Test
    fun doesNotTraverseDirectorySymlinksAndRefusesSymlinkTargets(@TempDir tempDir: File) {
        val generatorJar = buildFakeGeneratorJar(tempDir)
        val externalDir = tempDir.resolve("external-secret").apply { mkdirs() }
        val secretFile = externalDir.resolve("secret.txt").apply { writeText("do-not-delete") }
        val externalGenerated = externalDir.resolve("ExternalGenerated.java").apply {
            writeText("@Generated(author = \"iridium-openapi-generator\")\npublic class ExternalGenerated {}\n")
        }

        val projectDir = setupProject(tempDir.resolve("symlink-project"), generatorJar)
        val outputDir = projectDir.resolve("src/generated/openapi").apply { mkdirs() }
        Files.createSymbolicLink(outputDir.resolve("ext-link").toPath(), externalDir.toPath())

        projectDir.resolve("spec.yaml").writeText("GENERATE:com/example/api/UsersApi.java\n")
        runTask(projectDir, "runOpenApi")

        assertTrue(outputDir.resolve("com/example/api/UsersApi.java").isFile)
        assertTrue(secretFile.isFile, "External file behind directory symlink must remain intact")
        assertEquals("do-not-delete", secretFile.readText())
        assertTrue(
            externalGenerated.isFile,
            "Generated-looking file behind directory symlink must never be deleted",
        )

        // Attempt to write through a symlinked ancestor directory must be rejected.
        projectDir.resolve("spec.yaml").writeText("GENERATE:ext-link/InjectedApi.java\n")
        val targetSymlinkFailure = GradleRunner.create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withArguments("runOpenApi", "--console=plain", "--offline")
            .buildAndFail()
        assertTrue(
            targetSymlinkFailure.output.contains("symbolic link"),
            "Expected symlink refusal, output was:\n${targetSymlinkFailure.output}",
        )
        assertFalse(externalDir.resolve("InjectedApi.java").exists())

        // Symlinked outputDir itself must also be rejected.
        val symlinkRootProject = setupProject(tempDir.resolve("symlink-root-project"), generatorJar)
        val symlinkOutput = symlinkRootProject.resolve("src/generated/openapi")
        symlinkOutput.parentFile.mkdirs()
        Files.createSymbolicLink(symlinkOutput.toPath(), externalDir.toPath())
        symlinkRootProject.resolve("spec.yaml").writeText("GENERATE:com/example/api/UsersApi.java\n")
        val rootSymlinkFailure = GradleRunner.create()
            .withProjectDir(symlinkRootProject)
            .withPluginClasspath()
            .withArguments("runOpenApi", "--console=plain", "--offline")
            .buildAndFail()
        assertTrue(
            rootSymlinkFailure.output.contains("symbolic link"),
            "Expected symlink outputDir refusal, output was:\n${rootSymlinkFailure.output}",
        )
    }

    @Test
    fun failedGenerationLeavesExistingOutputDirUntouched(@TempDir tempDir: File) {
        val generatorJar = buildFakeGeneratorJar(tempDir)
        val projectDir = setupProject(tempDir.resolve("failure-project"), generatorJar)
        val outputDir = projectDir.resolve("src/generated/openapi").apply { mkdirs() }

        val existingGenerated = outputDir.resolve("com/example/api/ExistingApi.java")
        existingGenerated.parentFile.mkdirs()
        val existingContent = "@Generated(author = \"iridium-openapi-generator\")\npublic interface ExistingApi {}\n"
        existingGenerated.writeText(existingContent)

        val handWritten = outputDir.resolve("com/example/HandWritten.java")
        handWritten.writeText("package com.example;\npublic class HandWritten {}\n")

        projectDir.resolve("spec.yaml").writeText("FAIL\n")
        val result = GradleRunner.create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withArguments("runOpenApi", "--console=plain", "--offline")
            .buildAndFail()

        assertTrue(result.output.contains("iridiumGenerateOpenApi failed with exit code 1"), result.output)
        assertTrue(existingGenerated.isFile, "Existing generated file must remain untouched on failure")
        assertEquals(existingContent, existingGenerated.readText())
        assertTrue(handWritten.isFile, "Hand-written file must remain untouched on failure")
    }

    @Test
    fun forwardsTimeoutJvmArgsAndOptionalAllowedRemoteHosts(@TempDir tempDir: File) {
        val generatorJar = buildFakeGeneratorJar(tempDir)

        // Default: 15s timeout, no --allow-remote-host args.
        val defaultProject = setupProject(tempDir.resolve("default-opts"), generatorJar)
        defaultProject.resolve("spec.yaml").writeText("GENERATE:com/example/api/PingApi.java\n")
        val defaultResult = runTask(defaultProject, "runOpenApi")
        assertTrue(defaultResult.output.contains("CONNECT_TIMEOUT=15000"), defaultResult.output)
        assertTrue(defaultResult.output.contains("READ_TIMEOUT=15000"), defaultResult.output)
        assertTrue(defaultResult.output.contains("PROP_TIMEOUT=15"), defaultResult.output)
        assertFalse(defaultResult.output.contains("--allow-remote-host"), defaultResult.output)

        // Custom: 30s timeout and explicit allow-listed hosts.
        val customProject = setupProject(
            tempDir.resolve("custom-opts"),
            generatorJar,
            extraConfig = """
                allowedRemoteHosts.set(listOf("specs.example.com", "api.example.org"))
                downloadTimeoutSeconds.set(30)
            """.trimIndent(),
        )
        customProject.resolve("spec.yaml").writeText("GENERATE:com/example/api/PingApi.java\n")
        val customResult = runTask(customProject, "runOpenApi")
        assertTrue(customResult.output.contains("CONNECT_TIMEOUT=30000"), customResult.output)
        assertTrue(customResult.output.contains("READ_TIMEOUT=30000"), customResult.output)
        assertTrue(customResult.output.contains("PROP_TIMEOUT=30"), customResult.output)
        assertTrue(
            customResult.output.contains("ALLOWED_HOSTS=specs.example.com,api.example.org"),
            customResult.output,
        )
    }

    private fun runTask(projectDir: File, taskName: String) = GradleRunner.create()
        .withProjectDir(projectDir)
        .withPluginClasspath()
        .withArguments(taskName, "--console=plain", "--offline")
        .build()

    private fun setupProject(
        projectDir: File,
        generatorJar: File,
        extraConfig: String = "",
    ): File {
        projectDir.mkdirs()
        projectDir.resolve("settings.gradle.kts").writeText("rootProject.name = \"openapi-test\"\n")
        val escapedJar = generatorJar.absolutePath.replace("\\", "/")
        projectDir.resolve("build.gradle.kts").writeText(
            """
            import io.iridium4j.gradle.task.IridiumOpenApiGenerateTask

            plugins {
                java
                id("io.iridium4j") apply false
            }

            java {
                toolchain {
                    languageVersion.set(JavaLanguageVersion.of(25))
                }
            }

            tasks.register<IridiumOpenApiGenerateTask>("runOpenApi") {
                val toolchains = project.extensions.getByType(JavaToolchainService::class.java)
                javaLauncher.set(toolchains.launcherFor(java.toolchain))
                toolClasspath.from(file("$escapedJar"))
                inputSpec.set(layout.projectDirectory.file("spec.yaml"))
                outputDir.set(layout.projectDirectory.dir("src/generated/openapi"))
                mode.set("server")
                grouping.set("tag")
                interfaceSuffix.set("Api")
                generateModels.set(true)
                validation.set(true)
                openApiAnnotations.set(false)
                blocking.set(false)
                $extraConfig
            }
            """.trimIndent() + "\n",
        )
        return projectDir
    }

    private fun buildFakeGeneratorJar(tempDir: File): File {
        val srcRoot = tempDir.resolve("fake-gen-src").apply { mkdirs() }
        val classesRoot = tempDir.resolve("fake-gen-classes").apply { mkdirs() }
        val sourceFile = srcRoot.resolve("io/iridium4j/openapi/generator/cli/OpenApiGeneratorCommand.java")
        sourceFile.parentFile.mkdirs()
        sourceFile.writeText(
            """
            package io.iridium4j.openapi.generator.cli;

            import java.io.IOException;
            import java.nio.charset.StandardCharsets;
            import java.nio.file.Files;
            import java.nio.file.Path;
            import java.util.ArrayList;
            import java.util.List;

            public final class OpenApiGeneratorCommand {
                public static void main(final String[] args) throws IOException {
                    Path specPath = null;
                    Path outputPath = null;
                    final List<String> allowedHosts = new ArrayList<>();
                    for (int i = 0; i < args.length; i++) {
                        if ("--spec".equals(args[i]) && i + 1 < args.length) {
                            specPath = Path.of(args[++i]);
                        } else if ("--output".equals(args[i]) && i + 1 < args.length) {
                            outputPath = Path.of(args[++i]);
                        } else if ("--allow-remote-host".equals(args[i]) && i + 1 < args.length) {
                            allowedHosts.add(args[++i]);
                        }
                    }
                    System.out.println("CONNECT_TIMEOUT=" + System.getProperty("sun.net.client.defaultConnectTimeout"));
                    System.out.println("READ_TIMEOUT=" + System.getProperty("sun.net.client.defaultReadTimeout"));
                    System.out.println("PROP_TIMEOUT=" + System.getProperty("iridium.openapi.downloadTimeoutSeconds"));
                    if (!allowedHosts.isEmpty()) {
                        System.out.println("ALLOWED_HOSTS=" + String.join(",", allowedHosts));
                    }
                    if (specPath == null || outputPath == null) {
                        System.err.println("Missing --spec or --output");
                        System.exit(2);
                    }
                    final List<String> lines = Files.readAllLines(specPath, StandardCharsets.UTF_8);
                    for (final String line : lines) {
                        final String trimmed = line.trim();
                        if ("FAIL".equals(trimmed)) {
                            System.err.println("Simulated invalid OpenAPI spec");
                            System.exit(1);
                        }
                        if (trimmed.startsWith("GENERATE:")) {
                            final String rel = trimmed.substring("GENERATE:".length());
                            final Path target = outputPath.resolve(rel);
                            Files.createDirectories(target.getParent());
                            final String simpleName = target.getFileName().toString().replace(".java", "");
                            Files.writeString(
                                target,
                                "@Generated(author = \"iridium-openapi-generator\", version = \"1.0\")\n"
                                    + "public interface " + simpleName + " {}\n",
                                StandardCharsets.UTF_8
                            );
                        }
                    }
                }
            }
            """.trimIndent() + "\n",
        )

        val compiler = requireNotNull(ToolProvider.getSystemJavaCompiler()) {
            "JDK compiler is required for OpenAPI task tests"
        }
        val exitCode = compiler.run(
            null,
            null,
            null,
            "-d",
            classesRoot.absolutePath,
            sourceFile.absolutePath,
        )
        assertEquals(0, exitCode, "Fake OpenAPI generator class failed to compile")

        val jarFile = tempDir.resolve("fake-openapi-generator.jar")
        val classPath = classesRoot.resolve("io/iridium4j/openapi/generator/cli/OpenApiGeneratorCommand.class")
        JarOutputStream(jarFile.outputStream()).use { jar ->
            jar.putNextEntry(JarEntry("io/iridium4j/openapi/generator/cli/OpenApiGeneratorCommand.class"))
            jar.write(classPath.readBytes())
            jar.closeEntry()
        }
        return jarFile
    }
}
