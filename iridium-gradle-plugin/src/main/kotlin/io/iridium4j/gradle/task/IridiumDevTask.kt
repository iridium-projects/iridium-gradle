package io.iridium4j.gradle.task

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Nested
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.TaskAction
import org.gradle.jvm.toolchain.JavaLauncher
import org.gradle.process.ExecOperations
import java.io.File
import javax.inject.Inject

abstract class IridiumDevTask : DefaultTask() {

    private companion object {
        const val RESTART_EXIT_CODE = 42
        const val MAX_CONSECUTIVE_RAPID_RESTARTS = 5
        const val RAPID_RESTART_WINDOW_MILLIS = 3_000L
    }

    @get:Nested
    abstract val javaLauncher: Property<JavaLauncher>

    @get:Input
    abstract val mainClass: Property<String>

    @get:Classpath
    abstract val classpath: ConfigurableFileCollection

    @get:Classpath
    @get:Optional
    abstract val agentClasspath: ConfigurableFileCollection

    @get:InputFiles
    abstract val watchDirs: ConfigurableFileCollection

    @get:Input
    abstract val hotReload: Property<Boolean>

    @get:Input
    abstract val restartOnSchemaChange: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val host: Property<String>

    @get:Input
    @get:Optional
    abstract val port: Property<Int>

    @get:Input
    abstract val debug: Property<Boolean>

    @get:Input
    abstract val debugHost: Property<String>

    @get:Input
    abstract val debugPort: Property<Int>

    @get:Input
    abstract val jvmArgs: ListProperty<String>

    @get:Input
    abstract val appArgs: ListProperty<String>

    @get:Internal
    abstract val workingDir: Property<File>

    @get:Inject
    abstract val execOperations: ExecOperations

    init {
        debugHost.convention("127.0.0.1")
    }

    @TaskAction
    fun runDev() {
        val launcher = javaLauncher.get()
        val javaExecutable = launcher.executablePath.asFile.absolutePath
        val vendor = launcher.metadata.vendor

        val command = buildCommand(javaExecutable, vendor)
        val dir = workingDir.get()

        var rapidRestarts = 0
        while (rapidRestarts < MAX_CONSECUTIVE_RAPID_RESTARTS) {
            val startedAt = System.currentTimeMillis()
            val result = execOperations.exec {
                commandLine(command)
                workingDir(dir)
                standardOutput = System.out
                errorOutput = System.err
                isIgnoreExitValue = true
            }

            val exitCode = result.exitValue
            if (exitCode == 0) {
                return
            }

            if (exitCode == RESTART_EXIT_CODE && restartOnSchemaChange.get()) {
                val elapsed = System.currentTimeMillis() - startedAt
                if (elapsed < RAPID_RESTART_WINDOW_MILLIS) {
                    rapidRestarts++
                } else {
                    rapidRestarts = 0
                }
                logger.lifecycle("Iridium dev: restarting application (exit {})...", exitCode)
                continue
            }

            throw GradleException("Iridium dev process exited with code $exitCode")
        }

        throw GradleException(
            "Iridium dev aborted after $MAX_CONSECUTIVE_RAPID_RESTARTS rapid consecutive restarts",
        )
    }

    internal fun buildCommand(javaExecutable: String, vendor: String): List<String> {
        val command = ArrayList<String>()
        command += javaExecutable

        if (hotReload.get()) {
            val agentJar = agentClasspath.files.firstOrNull {
                it.isFile && it.name.startsWith("iridium-hot-reloading") && it.name.endsWith(".jar")
            } ?: agentClasspath.files.firstOrNull { it.isFile && it.name.endsWith(".jar") }

            if (agentJar != null) {
                val watched = watchDirs.files.joinToString(File.pathSeparator) { it.absolutePath }
                val agentArg = if (watched.isNotEmpty()) {
                    "-javaagent:${agentJar.absolutePath}=$watched"
                } else {
                    "-javaagent:${agentJar.absolutePath}"
                }
                command += agentArg
                command += "-Diridium.dev.restartOnSchemaChange=${restartOnSchemaChange.get()}"
            } else {
                logger.warn("Iridium dev: hot-reloading agent JAR not found on iridiumDevAgent classpath")
            }

            if (vendor.contains("JetBrains", ignoreCase = true)) {
                command += "-XX:+AllowEnhancedClassRedefinition"
            }
        }

        host.orNull?.takeIf { it.isNotBlank() }?.let {
            command += "-Diridium.server.host=$it"
        }
        port.orNull?.let {
            command += "-Diridium.server.port=$it"
        }

        if (debug.get()) {
            val formattedHost = formatDebugHost(debugHost.get())
            val dp = debugPort.get()
            command += "-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=$formattedHost:$dp"
        }

        command += jvmArgs.get()
        command += "-cp"
        command += classpath.asPath
        command += mainClass.get()
        command += appArgs.get()

        return command
    }

    private fun formatDebugHost(rawHost: String): String {
        if (rawHost.isEmpty() || rawHost.any { it.isWhitespace() || it == ',' || it.isISOControl() }) {
            throw GradleException(
                "Invalid iridium.dev.debugHost '$rawHost': must not be empty or contain whitespace or commas",
            )
        }
        val startsBracket = rawHost.startsWith('[')
        val endsBracket = rawHost.endsWith(']')
        if (startsBracket != endsBracket) {
            throw GradleException(
                "Invalid iridium.dev.debugHost '$rawHost': unmatched brackets in IPv6 literal",
            )
        }
        if (rawHost.contains(':') && !startsBracket) {
            return "[$rawHost]"
        }
        return rawHost
    }
}
