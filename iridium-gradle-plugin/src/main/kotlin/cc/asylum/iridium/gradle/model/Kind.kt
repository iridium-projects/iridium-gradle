package cc.asylum.iridium.gradle.model

enum class Kind {
  COMPONENT,
  EXTENSION,
  MODULE,
  ;

  fun fileName(): String {
    return name.lowercase() + ".properties"
  }
}
