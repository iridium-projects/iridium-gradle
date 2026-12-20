package cc.asylum.iridium.gradle.task

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Nested
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.OutputFiles
import org.gradle.api.tasks.TaskAction
import org.gradle.jvm.toolchain.JavaLauncher
import java.io.File

abstract class IridiumBeanGraphTask : DefaultTask() {

    private companion object {
        const val MAIN_CLASS = "cc.asylum.iridium.graph.cli.BeanGraphCommand"
    }

    @get:Nested
    abstract val javaLauncher: Property<JavaLauncher>

    @get:Input
    abstract val projectName: Property<String>

    @get:Classpath
    abstract val classpath: ConfigurableFileCollection

    @get:Classpath
    abstract val toolClasspath: ConfigurableFileCollection

    @get:OutputFile
    abstract val outputFile: RegularFileProperty

    @get:Input
    abstract val diagramFormats: ListProperty<String>

    @get:OutputFiles
    val diagramFiles: Provider<List<File>>
        get() = outputFile.zip(diagramFormats) { jsonFile, formats ->
            val base = jsonFile.asFile.absolutePath.removeSuffix(".json")
            formats
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() && it != "none" }
                .distinct()
                .map { ext -> File("$base.$ext") }
        }

    @TaskAction
    fun generate() {
        val output = outputFile.get().asFile
        output.parentFile?.mkdirs()

        val execClasspath = (toolClasspath.files + classpath.files)
            .filter { it.exists() }
            .distinctBy { it.absolutePath }
            .joinToString(File.pathSeparator) { it.absolutePath }

        val normalizedFormats = diagramFormats.get()
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .distinct()
        val formatArg = if (normalizedFormats.isEmpty()) "none" else normalizedFormats.joinToString(",")

        val javaExecutable = javaLauncher.get().executablePath.asFile.absolutePath
        val command = listOf(
            javaExecutable,
            "-Djava.awt.headless=true",
            "-cp",
            execClasspath,
            MAIN_CLASS,
            "--project",
            projectName.get(),
            "--output",
            output.absolutePath,
            "--format",
            formatArg,
        )

        val process = ProcessBuilder(command)
            .redirectErrorStream(true)
            .start()

        val processOutput = process.inputStream.bufferedReader().readText()
        val exitCode = process.waitFor()
        if (processOutput.isNotBlank()) {
            processOutput.lineSequence()
                .filter { it.isNotBlank() }
                .forEach { logger.lifecycle(it) }
        }

        if (exitCode != 0) {
            throw GradleException("iridiumBeanGraph failed with exit code $exitCode")
        }
    }
}
