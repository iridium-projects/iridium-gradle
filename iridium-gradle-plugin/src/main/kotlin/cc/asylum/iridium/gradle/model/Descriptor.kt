package cc.asylum.iridium.gradle.model

data class Descriptor(
  val kind: Kind,
  val coordinates: Coordinates,
  val provides: String?,
  val processors: List<String>,
  val mirrorProcessor: Boolean,
  val runtime: Boolean,
  val requires: List<String> = emptyList(),
) {

  fun slot(): String? = provides?.takeIf { it.isNotBlank() }
}
