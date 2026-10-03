package cc.asylum.iridium.gradle.resolve

import cc.asylum.iridium.gradle.model.Descriptor

internal data class Selection(
  val components: List<Descriptor>,
  val extensions: List<Descriptor>,
) {

  fun all(): List<Descriptor> = components + extensions
}
