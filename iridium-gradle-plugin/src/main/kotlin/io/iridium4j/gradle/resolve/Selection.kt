package io.iridium4j.gradle.resolve

import io.iridium4j.gradle.model.Descriptor

internal data class Selection(
  val components: List<Descriptor>,
  val extensions: List<Descriptor>,
  val modules: List<Descriptor> = emptyList(),
) {

  fun all(): List<Descriptor> = components + extensions
}
