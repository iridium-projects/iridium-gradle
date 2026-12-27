package io.iridium4j.gradle.resolve

import org.gradle.api.GradleException
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipFile

internal object RegistrarCollisionChecker {

    private const val IRIDIUM_SERVICES_PREFIX = "META-INF/services/io.iridium4j."

    fun verifyNoCollisions(classpathEntries: Iterable<File>) {
        val uniqueEntries = LinkedHashMap<String, File>()
        for (entry in classpathEntries) {
            if (!entry.exists()) {
                continue
            }
            val normalized = entry.toPath().toAbsolutePath().normalize().toString()
            uniqueEntries.putIfAbsent(normalized, entry)
        }

        val firstSeen = HashMap<String, String>()
        val duplicates = LinkedHashMap<String, MutableList<String>>()
        val iridiumServiceProviderClasses = HashSet<String>()

        for ((normalizedPath, entry) in uniqueEntries) {
            val seenInEntry = HashSet<String>()
            if (entry.isDirectory) {
                scanDirectory(entry, normalizedPath, seenInEntry, firstSeen, duplicates, iridiumServiceProviderClasses)
            } else if (entry.isFile && entry.name.endsWith(".jar", ignoreCase = true)) {
                scanJar(entry, normalizedPath, seenInEntry, firstSeen, duplicates, iridiumServiceProviderClasses)
            }
        }

        val collisions = duplicates.entries.filter { (classPath, _) ->
            isProtectedClass(classPath, iridiumServiceProviderClasses)
        }

        if (collisions.isNotEmpty()) {
            val details = collisions.joinToString("\n") { (classPath, sources) ->
                val className = classPath.removeSuffix(".class").replace('/', '.')
                "  - $className ($classPath) found in:\n" + sources.joinToString("\n") { "      * $it" }
            }
            throw GradleException(
                "Duplicate Iridium generated registrar or service provider class(es) detected on shadowJar classpath. " +
                    "Ensure every module compiles with a distinct -Airidium.codegen.module value or distinct package prefix:\n$details",
            )
        }
    }

    private fun scanDirectory(
        rootDir: File,
        sourceLabel: String,
        seenInEntry: MutableSet<String>,
        firstSeen: MutableMap<String, String>,
        duplicates: MutableMap<String, MutableList<String>>,
        iridiumServiceProviderClasses: MutableSet<String>,
    ) {
        val rootPath = rootDir.toPath()
        Files.walk(rootPath).use { stream ->
            val iterator = stream.iterator()
            while (iterator.hasNext()) {
                val path = iterator.next()
                if (!Files.isRegularFile(path)) {
                    continue
                }
                val relative = rootPath.relativize(path).toString().replace(File.separatorChar, '/')
                if (relative.endsWith(".class")) {
                    recordClass(relative, sourceLabel, seenInEntry, firstSeen, duplicates)
                } else if (isIridiumServiceFile(relative)) {
                    val content = Files.readString(path)
                    addServiceProviders(content, iridiumServiceProviderClasses)
                }
            }
        }
    }

    private fun scanJar(
        jarFile: File,
        sourceLabel: String,
        seenInEntry: MutableSet<String>,
        firstSeen: MutableMap<String, String>,
        duplicates: MutableMap<String, MutableList<String>>,
        iridiumServiceProviderClasses: MutableSet<String>,
    ) {
        ZipFile(jarFile).use { zip ->
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val zipEntry = entries.nextElement()
                if (zipEntry.isDirectory) {
                    continue
                }
                val name = zipEntry.name
                if (name.endsWith(".class")) {
                    recordClass(name, sourceLabel, seenInEntry, firstSeen, duplicates)
                } else if (isIridiumServiceFile(name)) {
                    val content = zip.getInputStream(zipEntry).bufferedReader().use { it.readText() }
                    addServiceProviders(content, iridiumServiceProviderClasses)
                }
            }
        }
    }

    private fun recordClass(
        classPath: String,
        sourceLabel: String,
        seenInEntry: MutableSet<String>,
        firstSeen: MutableMap<String, String>,
        duplicates: MutableMap<String, MutableList<String>>,
    ) {
        if (!seenInEntry.add(classPath)) {
            return
        }
        val previous = firstSeen.putIfAbsent(classPath, sourceLabel)
        if (previous != null) {
            val sources = duplicates.getOrPut(classPath) { mutableListOf(previous) }
            sources.add(sourceLabel)
        }
    }

    private fun isIridiumServiceFile(relativePath: String): Boolean {
        if (!relativePath.startsWith(IRIDIUM_SERVICES_PREFIX)) {
            return false
        }
        val fileName = relativePath.removePrefix("META-INF/services/")
        return !fileName.contains('/')
    }

    private fun addServiceProviders(content: String, target: MutableSet<String>) {
        for (line in content.lineSequence()) {
            val fqcn = line.substringBefore('#').trim()
            if (fqcn.isNotEmpty()) {
                target.add(fqcn.replace('.', '/') + ".class")
            }
        }
    }

    private fun isProtectedClass(
        classPath: String,
        iridiumServiceProviderClasses: Set<String>,
    ): Boolean {
        if (classPath.endsWith("RegistrarGenerated.class")) {
            return true
        }
        if (classPath == "OpenApiMetadataGenerated.class" || classPath.endsWith("/OpenApiMetadataGenerated.class")) {
            return true
        }
        return classPath in iridiumServiceProviderClasses
    }
}
