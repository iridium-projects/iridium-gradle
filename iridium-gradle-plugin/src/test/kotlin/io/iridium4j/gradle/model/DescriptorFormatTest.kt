package io.iridium4j.gradle.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.Properties

class DescriptorFormatTest {

  @Test
  fun roundTripsAComponent() {
    val descriptor = Descriptor(
      kind = Kind.COMPONENT,
      coordinates = Coordinates("io.iridium4j", "iridium-web-undertow", "0.0.1"),
      provides = "web-server",
      processors = emptyList(),
      mirrorProcessor = false,
      runtime = true,
    )

    val properties = Properties()
    properties.load(DescriptorFormat.write(descriptor).byteInputStream())

    assertEquals(descriptor, DescriptorFormat.read(properties))
  }

  @Test
  fun roundTripsAnExtensionWithProcessors() {
    val descriptor = Descriptor(
      kind = Kind.EXTENSION,
      coordinates = Coordinates("io.iridium4j", "iridium-data-jimmer", "0.0.1"),
      provides = null,
      processors = listOf("org.babyfish.jimmer:jimmer-apt"),
      mirrorProcessor = true,
      runtime = true,
    )

    val properties = Properties()
    properties.load(DescriptorFormat.write(descriptor).byteInputStream())

    assertEquals(descriptor, DescriptorFormat.read(properties))
  }

  @Test
  fun roundTripsAModuleWithRequiredSlots() {
    val descriptor = Descriptor(
      kind = Kind.MODULE,
      coordinates = Coordinates("io.iridium4j", "iridium-serialization", ""),
      provides = null,
      processors = emptyList(),
      mirrorProcessor = true,
      runtime = false,
      requires = listOf("json", "xml"),
    )

    val properties = Properties()
    properties.load(DescriptorFormat.write(descriptor).byteInputStream())

    assertEquals(descriptor, DescriptorFormat.read(properties))
  }
}
