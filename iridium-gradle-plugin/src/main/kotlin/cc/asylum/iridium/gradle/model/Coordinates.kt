package cc.asylum.iridium.gradle.model

data class Coordinates(
  val group: String,
  val name: String,
  val version: String,
) {

  fun notation(): String {
    return if (version.isBlank()) "$group:$name" else "$group:$name:$version"
  }
}
