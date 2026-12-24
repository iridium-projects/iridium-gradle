package cc.asylum.iridium.gradle.model

import java.io.File
import java.util.Properties

object DescriptorFormat {

  const val DIRECTORY: String = "META-INF/iridium"

  fun write(descriptor: Descriptor): String {
    val lines = ArrayList<String>()
    lines += "kind=${descriptor.kind.name.lowercase()}"
    lines += "group=${descriptor.coordinates.group}"
    lines += "name=${descriptor.coordinates.name}"
    if (descriptor.coordinates.version.isNotBlank()) {
      lines += "version=${descriptor.coordinates.version}"
    }
    if (!descriptor.provides.isNullOrBlank()) {
      lines += "provides=${descriptor.provides}"
    }

    lines += "mirrorProcessor=${descriptor.mirrorProcessor}"
    lines += "runtime=${descriptor.runtime}"

    if (descriptor.requires.isNotEmpty()) {
      lines += "requires=${descriptor.requires.joinToString(",")}"
    }

    if (descriptor.processors.isNotEmpty()) {
      lines += "processors=${descriptor.processors.joinToString(",")}"
    }
    return lines.joinToString("\n", postfix = "\n")
  }

  fun read(file: File): Descriptor {
    val properties = Properties()
    file.reader().use { properties.load(it) }
    return read(properties)
  }

  fun read(properties: Properties): Descriptor {
    val kind = Kind.valueOf(properties.getProperty("kind", "").uppercase())
    val processors = properties.getProperty("processors", "")
      .split(',')
      .map { it.trim() }
      .filter { it.isNotEmpty() }

    val requires = properties.getProperty("requires", "")
      .split(',')
      .map { it.trim() }
      .filter { it.isNotEmpty() }
    val defaultRuntime = if (kind == Kind.MODULE) "false" else "true"

    return Descriptor(
      kind = kind,
      coordinates = Coordinates(
        properties.getProperty("group", ""),
        properties.getProperty("name", ""),
        properties.getProperty("version", ""),
      ),
      provides = properties.getProperty("provides")?.takeIf { it.isNotBlank() },
      processors = processors,
      mirrorProcessor = properties.getProperty("mirrorProcessor", "false").toBoolean(),
      runtime = properties.getProperty("runtime", defaultRuntime).toBoolean(),
      requires = requires,
    )
  }
}
