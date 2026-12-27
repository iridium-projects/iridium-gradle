package io.iridium4j.gradle.task

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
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
import org.gradle.process.ExecOperations
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.FileVisitOption
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.BasicFileAttributes
import java.util.EnumSet
import javax.inject.Inject

abstract class IridiumOpenApiGenerateTask : DefaultTask() {

    internal companion object {
        const val MAIN_CLASS = "io.iridium4j.openapi.generator.cli.OpenApiGeneratorCommand"
        const val MANIFEST_FILE = ".iridium-openapi-generated"
        private const val GENERATED_ANNOTATION = "@Generated("
        private const val GENERATOR_AUTHOR = "\"iridium-openapi-generator\""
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

    @get:Input
    abstract val allowedRemoteHosts: ListProperty<String>

    @get:Input
    abstract val downloadTimeoutSeconds: Property<Int>

    @get:Inject
    abstract val execOperations: ExecOperations

    init {
        allowedRemoteHosts.convention(emptyList())
        downloadTimeoutSeconds.convention(15)
    }

    @TaskAction
    fun generate() {
        val outputPath = outputDir.get().asFile.toPath().toAbsolutePath().normalize()
        validateOutputRoot(outputPath)

        val timeoutSec = downloadTimeoutSeconds.get()
        val jvmOptions = buildJvmArgs(timeoutSec)

        val stagingDir = temporaryDir.resolve("openapi-staging")
        val stagingPath = stagingDir.toPath().toAbsolutePath().normalize()
        deleteDirectoryNoFollow(stagingPath)
        Files.createDirectories(stagingPath)

        val processArgs = buildArgs(stagingDir)
        val execFiles = toolClasspath.files
            .filter { it.exists() }
            .distinctBy { it.absolutePath }

        val combinedOutput = ByteArrayOutputStream()
        val result = execOperations.javaexec {
            executable = javaLauncher.get().executablePath.asFile.absolutePath
            classpath(execFiles)
            mainClass.set(MAIN_CLASS)
            jvmArgs(jvmOptions)
            args(processArgs)
            standardOutput = combinedOutput
            errorOutput = combinedOutput
            isIgnoreExitValue = true
        }

        val processOutput = combinedOutput.toString(StandardCharsets.UTF_8)
        logOutput(processOutput)

        if (result.exitValue != 0) {
            deleteDirectoryNoFollow(stagingPath)
            throw GradleException("iridiumGenerateOpenApi failed with exit code ${result.exitValue}")
        }

        try {
            syncStagedOutput(stagingPath, outputPath)
        } finally {
            deleteDirectoryNoFollow(stagingPath)
        }
    }

    internal fun buildJvmArgs(timeoutSec: Int): List<String> {
        if (timeoutSec <= 0) {
            throw GradleException("iridium.openApi.downloadTimeoutSeconds must be > 0, got $timeoutSec")
        }
        val timeoutMs = Math.multiplyExact(timeoutSec.toLong(), 1_000L)
        return listOf(
            "-Dsun.net.client.defaultConnectTimeout=$timeoutMs",
            "-Dsun.net.client.defaultReadTimeout=$timeoutMs",
            "-Diridium.openapi.downloadTimeoutSeconds=$timeoutSec",
        )
    }

    internal fun buildArgs(stagingDir: File): List<String> {
        val args = mutableListOf(
            "--spec",
            inputSpec.get().asFile.absolutePath,
            "--output",
            stagingDir.absolutePath,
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
        for (host in allowedRemoteHosts.get()) {
            val trimmed = host.trim()
            if (trimmed.isNotEmpty()) {
                args.add("--allow-remote-host")
                args.add(trimmed)
            }
        }
        return args
    }

    internal fun syncStagedOutput(stagingPath: Path, outputPath: Path) {
        validateOutputRoot(outputPath)

        val manifestPath = outputPath.resolve(MANIFEST_FILE)
        if (Files.isSymbolicLink(manifestPath)) {
            throw GradleException("Refusing to read or overwrite symbolic link '$manifestPath'")
        }
        val previousManifest = readManifest(manifestPath)
        val stagedFiles = collectStagedFiles(stagingPath)

        // Phase 1: verify no symlinks or collisions with hand-written files before mutating outputDir.
        for (relPath in stagedFiles.keys) {
            val target = outputPath.resolve(relPath).normalize()
            if (!target.startsWith(outputPath) || target == outputPath) {
                throw GradleException("Refusing to write staged OpenAPI file outside outputDir: '$relPath'")
            }
            verifyNoSymlinkSegments(outputPath, target)
            if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
                if (!isGeneratedByOpenApi(target, relPath, previousManifest)) {
                    throw GradleException("Refusing to overwrite non-generated file '$target'")
                }
            }
        }

        // Phase 2: remove stale previously-generated files without traversing symlinks.
        val dirsWithDeletions = LinkedHashSet<Path>()
        if (Files.exists(outputPath, LinkOption.NOFOLLOW_LINKS)) {
            Files.walkFileTree(
                outputPath,
                EnumSet.noneOf(FileVisitOption::class.java),
                Int.MAX_VALUE,
                object : SimpleFileVisitor<Path>() {
                    override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
                        if (dir != outputPath && (attrs.isSymbolicLink || Files.isSymbolicLink(dir))) {
                            return FileVisitResult.SKIP_SUBTREE
                        }
                        return FileVisitResult.CONTINUE
                    }

                    override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                        if (attrs.isSymbolicLink || Files.isSymbolicLink(file) || !attrs.isRegularFile) {
                            return FileVisitResult.CONTINUE
                        }
                        val relPath = outputPath.relativize(file).toString().replace(File.separatorChar, '/')
                        if (relPath == MANIFEST_FILE || relPath in stagedFiles) {
                            return FileVisitResult.CONTINUE
                        }
                        if (isStaleGeneratedFile(file, relPath, previousManifest)) {
                            Files.delete(file)
                            file.parent?.let { dirsWithDeletions.add(it) }
                        }
                        return FileVisitResult.CONTINUE
                    }
                },
            )
            pruneEmptyDirs(dirsWithDeletions, outputPath)
        }

        // Phase 3: copy staged files and update manifest.
        Files.createDirectories(outputPath)
        for ((relPath, stagedFile) in stagedFiles) {
            val target = outputPath.resolve(relPath).normalize()
            target.parent?.let { Files.createDirectories(it) }
            Files.copy(stagedFile, target, StandardCopyOption.REPLACE_EXISTING)
        }

        val manifestContent = if (stagedFiles.isEmpty()) {
            ""
        } else {
            stagedFiles.keys.sorted().joinToString("\n") + "\n"
        }
        Files.writeString(manifestPath, manifestContent, StandardCharsets.UTF_8)
    }

    private fun validateOutputRoot(outputPath: Path) {
        if (Files.isSymbolicLink(outputPath)) {
            throw GradleException("Refusing to write OpenAPI sources into symbolic link outputDir '$outputPath'")
        }
        if (Files.exists(outputPath, LinkOption.NOFOLLOW_LINKS) &&
            !Files.isDirectory(outputPath, LinkOption.NOFOLLOW_LINKS)
        ) {
            throw GradleException("OpenAPI outputDir '$outputPath' exists and is not a directory")
        }
    }

    private fun readManifest(manifestPath: Path): Set<String> {
        if (!Files.isRegularFile(manifestPath, LinkOption.NOFOLLOW_LINKS)) {
            return emptySet()
        }
        return Files.readAllLines(manifestPath, StandardCharsets.UTF_8)
            .asSequence()
            .map { it.trim().replace('\\', '/') }
            .filter { it.isNotEmpty() && !it.startsWith("/") && !it.split('/').contains("..") }
            .toSet()
    }

    private fun collectStagedFiles(stagingPath: Path): Map<String, Path> {
        val result = LinkedHashMap<String, Path>()
        if (!Files.exists(stagingPath, LinkOption.NOFOLLOW_LINKS)) {
            return result
        }
        Files.walkFileTree(
            stagingPath,
            EnumSet.noneOf(FileVisitOption::class.java),
            Int.MAX_VALUE,
            object : SimpleFileVisitor<Path>() {
                override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
                    if (attrs.isSymbolicLink || Files.isSymbolicLink(dir)) {
                        throw GradleException("OpenAPI generator produced unexpected symbolic link '$dir'")
                    }
                    return FileVisitResult.CONTINUE
                }

                override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                    if (attrs.isSymbolicLink || Files.isSymbolicLink(file)) {
                        throw GradleException("OpenAPI generator produced unexpected symbolic link '$file'")
                    }
                    if (!attrs.isRegularFile) {
                        return FileVisitResult.CONTINUE
                    }
                    val relPath = stagingPath.relativize(file).toString().replace(File.separatorChar, '/')
                    if (relPath != MANIFEST_FILE) {
                        result[relPath] = file
                    }
                    return FileVisitResult.CONTINUE
                }
            },
        )
        return result
    }

    private fun verifyNoSymlinkSegments(outputPath: Path, target: Path) {
        val relative = outputPath.relativize(target)
        var current = outputPath
        val count = relative.nameCount
        for (i in 0 until count) {
            current = current.resolve(relative.getName(i))
            if (Files.isSymbolicLink(current)) {
                throw GradleException("Refusing to traverse or overwrite symbolic link '$current'")
            }
            val isIntermediate = i < count - 1
            if (isIntermediate &&
                Files.exists(current, LinkOption.NOFOLLOW_LINKS) &&
                !Files.isDirectory(current, LinkOption.NOFOLLOW_LINKS)
            ) {
                throw GradleException("Refusing to overwrite non-directory '$current'")
            }
        }
    }

    private fun isGeneratedByOpenApi(
        file: Path,
        relPath: String,
        previousManifest: Set<String>,
    ): Boolean {
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
            return false
        }
        return relPath in previousManifest || containsGeneratedMarker(file)
    }

    private fun isStaleGeneratedFile(
        file: Path,
        relPath: String,
        previousManifest: Set<String>,
    ): Boolean {
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
            return false
        }
        if (relPath in previousManifest) {
            return true
        }
        return relPath.endsWith(".java") && containsGeneratedMarker(file)
    }

    private fun containsGeneratedMarker(file: Path): Boolean {
        return try {
            val content = Files.readString(file, StandardCharsets.UTF_8)
            content.contains(GENERATED_ANNOTATION) && content.contains(GENERATOR_AUTHOR)
        } catch (_: Exception) {
            false
        }
    }

    private fun pruneEmptyDirs(dirs: Set<Path>, stopAt: Path) {
        for (startDir in dirs) {
            var current: Path? = startDir
            while (current != null && current != stopAt && current.startsWith(stopAt)) {
                if (Files.isSymbolicLink(current) ||
                    !Files.isDirectory(current, LinkOption.NOFOLLOW_LINKS) ||
                    !isDirectoryEmpty(current)
                ) {
                    break
                }
                Files.delete(current)
                current = current.parent
            }
        }
    }

    private fun isDirectoryEmpty(dir: Path): Boolean {
        Files.newDirectoryStream(dir).use { stream ->
            return !stream.iterator().hasNext()
        }
    }

    private fun deleteDirectoryNoFollow(root: Path) {
        if (!Files.exists(root, LinkOption.NOFOLLOW_LINKS)) {
            return
        }
        if (Files.isSymbolicLink(root) || !Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) {
            Files.deleteIfExists(root)
            return
        }
        Files.walkFileTree(
            root,
            EnumSet.noneOf(FileVisitOption::class.java),
            Int.MAX_VALUE,
            object : SimpleFileVisitor<Path>() {
                override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
                    if (attrs.isSymbolicLink || Files.isSymbolicLink(dir)) {
                        Files.delete(dir)
                        return FileVisitResult.SKIP_SUBTREE
                    }
                    return FileVisitResult.CONTINUE
                }

                override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                    Files.delete(file)
                    return FileVisitResult.CONTINUE
                }

                override fun postVisitDirectory(dir: Path, exc: java.io.IOException?): FileVisitResult {
                    if (exc != null) {
                        throw exc
                    }
                    Files.deleteIfExists(dir)
                    return FileVisitResult.CONTINUE
                }
            },
        )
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
