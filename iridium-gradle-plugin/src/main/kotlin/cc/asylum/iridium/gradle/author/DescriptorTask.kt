package cc.asylum.iridium.gradle.author

import cc.asylum.iridium.gradle.model.Coordinates
import cc.asylum.iridium.gradle.model.Descriptor
import cc.asylum.iridium.gradle.model.DescriptorFormat
import cc.asylum.iridium.gradle.model.Kind
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction

abstract class DescriptorTask : DefaultTask() {

  @get:Input
  abstract val kind: Property<Kind>

  @get:Input
  abstract val moduleGroup: Property<String>

  @get:Input
  abstract val moduleName: Property<String>

  @get:Input
  abstract val moduleVersion: Property<String>

  @get:Input
  @get:Optional
  abstract val provides: Property<String>

  @get:Input
  abstract val requires: ListProperty<String>

  @get:Input
  abstract val processors: ListProperty<String>

  @get:Input
  abstract val mirrorProcessor: Property<Boolean>

  @get:Input
  abstract val runtime: Property<Boolean>

  @get:OutputDirectory
  abstract val outputDirectory: DirectoryProperty

  @TaskAction
  fun write() {
    val descriptor = Descriptor(
      kind = kind.get(),
      coordinates = Coordinates(moduleGroup.get(), moduleName.get(), moduleVersion.get()),
      provides = provides.orNull,
      processors = processors.get(),
      mirrorProcessor = mirrorProcessor.get(),
      runtime = runtime.get(),
      requires = requires.get(),
    )
    val directory = outputDirectory.get().asFile.resolve(DescriptorFormat.DIRECTORY)
    directory.mkdirs()
    directory.resolve(descriptor.kind.fileName()).writeText(DescriptorFormat.write(descriptor))
  }
}
