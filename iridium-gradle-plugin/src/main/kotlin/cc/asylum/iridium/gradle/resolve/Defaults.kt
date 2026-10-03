package cc.asylum.iridium.gradle.resolve

import cc.asylum.iridium.gradle.model.Coordinates
import cc.asylum.iridium.gradle.model.Descriptor
import cc.asylum.iridium.gradle.model.Kind
import cc.asylum.iridium.gradle.model.Slots

internal object Defaults {

  fun components(version: String): List<Descriptor> {
    return listOf(
      Descriptor(
        kind = Kind.COMPONENT,
        coordinates = Coordinates("cc.asylum", "iridium-web-undertow", version),
        provides = Slots.WEB_SERVER,
        processors = emptyList(),
        mirrorProcessor = false,
        runtime = true,
      ),

      Descriptor(
        kind = Kind.COMPONENT,
        coordinates = Coordinates("io.avaje", "avaje-jsonb-generator", ""),
        provides = Slots.JSON,
        processors = listOf("io.avaje:avaje-jsonb-generator"),
        mirrorProcessor = false,
        runtime = false,
      ),
    )
  }
}
