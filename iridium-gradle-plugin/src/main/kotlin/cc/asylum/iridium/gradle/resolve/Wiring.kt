package cc.asylum.iridium.gradle.resolve

import cc.asylum.iridium.gradle.dependency.Contributions
import cc.asylum.iridium.gradle.dependency.Declared
import cc.asylum.iridium.gradle.dependency.ModuleRef
import cc.asylum.iridium.gradle.model.Descriptor
import org.gradle.api.Project

internal object Wiring {

  fun apply(project: Project, selection: Selection) {
    val declared = Declared.modules(project)
    for (descriptor in selection.all()) {
      val module = declared.firstOrNull { it.matches(descriptor.coordinates) }
      if (descriptor.runtime && module == null) {
        Contributions.add(project, "implementation", descriptor.coordinates.notation())
      }

      wireProcessors(project, descriptor, module)
    }

    for (descriptor in selection.modules) {
      val module = declared.firstOrNull { it.matches(descriptor.coordinates) }
      wireProcessors(project, descriptor, module)
    }
  }

  private fun wireProcessors(project: Project, descriptor: Descriptor, module: ModuleRef?) {
    if (descriptor.mirrorProcessor) {
      val source = module ?: ModuleRef(
        descriptor.coordinates.group,
        descriptor.coordinates.name,
        descriptor.coordinates.version.takeIf { it.isNotBlank() },
        null,
      )
      Contributions.mirror(project, source, "annotationProcessor")
    }

    for (processor in descriptor.processors) {
      Contributions.add(project, "annotationProcessor", processor)
    }
  }
}
