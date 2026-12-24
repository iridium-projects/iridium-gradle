package cc.asylum.iridium.gradle.task

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Nested
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction
import org.gradle.jvm.toolchain.JavaLauncher
import java.io.File

abstract class IridiumValidateTask : DefaultTask() {

    private companion object {
        const val MAIN_CLASS = "cc.asylum.iridium.validator.cli.BuildValidatorCommand"
    }

    @get:Nested
    abstract val javaLauncher: Property<JavaLauncher>

    @get:Input
    abstract val projectName: Property<String>

    @get:Classpath
    abstract val appClasspath: ConfigurableFileCollection

    @get:Classpath
    abstract val toolClasspath: ConfigurableFileCollection

    @get:Input
    abstract val disabledSlots: SetProperty<String>

    @get:Input
    abstract val profiles: ListProperty<String>

    @get:Input
    abstract val ignoredConfigKeys: SetProperty<String>

    @get:Input
    abstract val properties: MapProperty<String, String>

    @get:Input
    abstract val includeEnvironment: Property<Boolean>

    @get:Input
    abstract val checkConfig: Property<Boolean>

    @get:Input
    abstract val checkComponents: Property<Boolean>

    @get:Input
    abstract val checkBeans: Property<Boolean>

    @get:Input
    abstract val failOnError: Property<Boolean>

    @get:Input
    abstract val failOnWarning: Property<Boolean>

    @get:OutputFile
    abstract val reportFile: RegularFileProperty

    init {
        outputs.upToDateWhen { !includeEnvironment.get() }
    }

    @TaskAction
    fun validate() {
        val report = reportFile.get().asFile
        report.parentFile?.mkdirs()

        temporaryDir.mkdirs()
        val classpathListFile = File(temporaryDir, "app-classpath.txt")
        val entries = appClasspath.files
            .filter { it.exists() }
            .distinctBy { it.absolutePath }
            .map { it.absolutePath }
        classpathListFile.writeText(entries.joinToString(System.lineSeparator()))

        val execToolClasspath = toolClasspath.files
            .filter { it.exists() }
            .distinctBy { it.absolutePath }
            .joinToString(File.pathSeparator) { it.absolutePath }

        val command = buildCommand(classpathListFile, report, execToolClasspath)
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
            throw GradleException("iridiumValidate failed with exit code $exitCode")
        }
    }

    private fun buildCommand(
        classpathListFile: File,
        report: File,
        execToolClasspath: String,
    ): List<String> {
        val args = mutableListOf(
            javaLauncher.get().executablePath.asFile.absolutePath,
            "-Djava.awt.headless=true",
            "-cp",
            execToolClasspath,
            MAIN_CLASS,
            "--project",
            projectName.get(),
            "--app-classpath-file",
            classpathListFile.absolutePath,
            "--report",
            report.absolutePath,
            "--include-env=${includeEnvironment.get()}",
            "--check-config=${checkConfig.get()}",
            "--check-components=${checkComponents.get()}",
            "--check-beans=${checkBeans.get()}",
            "--fail-on-error=${failOnError.get()}",
            "--fail-on-warning=${failOnWarning.get()}",
        )

        val activeProfiles = profiles.get().filter { it.isNotBlank() }
        if (activeProfiles.isNotEmpty()) {
            args.add("--profiles")
            args.add(activeProfiles.joinToString(","))
        }
        for (slot in disabledSlots.get()) {
            args.add("--disabled-slot")
            args.add(slot)
        }
        for (key in ignoredConfigKeys.get()) {
            args.add("--ignore-config-key")
            args.add(key)
        }
        for ((k, v) in properties.get()) {
            args.add("--property")
            args.add("$k=$v")
        }
        return args
    }
}
