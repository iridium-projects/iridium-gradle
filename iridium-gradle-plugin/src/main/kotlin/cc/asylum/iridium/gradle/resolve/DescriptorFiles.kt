package cc.asylum.iridium.gradle.resolve

import cc.asylum.iridium.gradle.model.Descriptor
import cc.asylum.iridium.gradle.model.DescriptorFormat
import cc.asylum.iridium.gradle.model.Kind
import java.io.File
import java.util.Properties
import java.util.zip.ZipFile

internal object DescriptorFiles {

  fun read(file: File): List<Descriptor> {
    return when {
      file.isDirectory -> Kind.entries.mapNotNull { kind ->
        val candidate = file.resolve(DescriptorFormat.DIRECTORY).resolve(kind.fileName())
        if (candidate.isFile) DescriptorFormat.read(candidate) else null
      }

      file.isFile && file.name.endsWith(".jar") -> fromJar(file)
      else -> emptyList()
    }
  }

  private fun fromJar(file: File): List<Descriptor> {
    return ZipFile(file).use { zip ->
      Kind.entries.mapNotNull { kind ->
        val entry = zip.getEntry("${DescriptorFormat.DIRECTORY}/${kind.fileName()}") ?: return@mapNotNull null
        val properties = Properties()
        zip.getInputStream(entry).use { properties.load(it) }
        DescriptorFormat.read(properties)
      }
    }
  }
}
