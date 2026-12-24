package cc.asylum.iridium.gradle.author

import org.gradle.api.Project
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property

abstract class AuthorSpec(project: Project) {

  val provides: Property<String> = project.objects.property(String::class.java)
  val requires: ListProperty<String> = project.objects.listProperty(String::class.java)
  val processors: ListProperty<String> = project.objects.listProperty(String::class.java)
  val mirrorProcessor: Property<Boolean> = project.objects.property(Boolean::class.java)
  val runtime: Property<Boolean> = project.objects.property(Boolean::class.java).convention(true)
}
