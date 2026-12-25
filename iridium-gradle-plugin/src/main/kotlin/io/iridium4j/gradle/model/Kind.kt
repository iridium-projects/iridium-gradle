package io.iridium4j.gradle.model

enum class Kind {
  COMPONENT,
  EXTENSION,
  MODULE,
  ;

  fun fileName(): String {
    return name.lowercase() + ".properties"
  }
}
