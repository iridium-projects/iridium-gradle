package cc.asylum.iridium.gradle.task

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Nested
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.jvm.toolchain.JavaLauncher
import java.io.File

abstract class IridiumOpenApiGenerateTask : DefaultTask() {

    private companion object {
        const val MAIN_CLASS = "cc.asylum.iridium.openapi.generator.cli.OpenApiGeneratorCommand"
    }

    @get:Nested
    abstract val javaLauncher: Property<JavaLauncher>

    @get:Classpath
    abstract val toolClasspath: ConfigurableFileCollection

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val inputSpec: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @get:Input
    @get:Optional
    abstract val basePackage: Property<String>

    @get:Input
    @get:Optional
    abstract val apiPackage: Property<String>

    @get:Input
    @get:Optional
    abstract val modelPackage: Property<String>

    @get:Input
    abstract val mode: Property<String>

    @get:Input
    abstract val grouping: Property<String>

    @get:Input
    abstract val interfaceSuffix: Property<String>

    @get:Input
    abstract val generateModels: Property<Boolean>

    @get:Input
    abstract val validation: Property<Boolean>

    @get:Input
    abstract val openApiAnnotations: Property<Boolean>

    @get:Input
    abstract val blocking: Property<Boolean>

    @TaskAction
    fun generate() {
        val output = outputDir.get().asFile
        if (output.exists()) {
            output.deleteRecursively()
        }
        output.mkdirs()

        val execClasspath = toolClasspath.files
            .filter { it.exists() }
            .distinctBy { it.absolutePath }
            .joinToString(File.pathSeparator) { it.absolutePath }

        val command = buildCommand(output, execClasspath)
        val process = ProcessBuilder(command)
            .redirectErrorStream(true)
            .start()

        val processOutput = process.inputStream.bufferedReader().readText()
        val exitCode = process.waitFor()
        logOutput(processOutput)

        if (exitCode != 0) {
            throw GradleException("iridiumGenerateOpenApi failed with exit code $exitCode")
        }
    }

    private fun buildCommand(output: File, execClasspath: String): List<String> {
        val args = mutableListOf(
            javaLauncher.get().executablePath.asFile.absolutePath,
            "-cp",
            execClasspath,
            MAIN_CLASS,
            "--spec",
            inputSpec.get().asFile.absolutePath,
            "--output",
            output.absolutePath,
            "--mode",
            mode.get(),
            "--grouping",
            grouping.get(),
            "--interface-suffix",
            interfaceSuffix.get(),
            "--generate-models=${generateModels.get()}",
            "--validation=${validation.get()}",
            "--openapi-annotations=${openApiAnnotations.get()}",
            "--blocking=${blocking.get()}",
        )
        addOptionalOption(args, "--base-package", basePackage)
        addOptionalOption(args, "--api-package", apiPackage)
        addOptionalOption(args, "--model-package", modelPackage)
        return args
    }

    private fun addOptionalOption(args: MutableList<String>, flag: String, property: Property<String>) {
        val value = property.orNull?.trim()
        if (!value.isNullOrEmpty()) {
            args.add(flag)
            args.add(value)
        }
    }

    private fun logOutput(output: String) {
        if (output.isBlank()) {
            return
        }
        output.lineSequence()
            .filter { it.isNotBlank() }
            .forEach { logger.lifecycle(it) }
    }
}
