package cc.asylum.iridium.gradle.model

enum class Kind {
  COMPONENT,
  EXTENSION,
  ;

  fun fileName(): String {
    return name.lowercase() + ".properties"
  }
}
