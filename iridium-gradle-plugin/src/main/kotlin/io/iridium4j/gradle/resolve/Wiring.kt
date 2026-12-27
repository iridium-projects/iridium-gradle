package io.iridium4j.gradle.resolve

import io.iridium4j.gradle.dependency.Contributions
import io.iridium4j.gradle.dependency.Declared
import io.iridium4j.gradle.dependency.ModuleRef
import io.iridium4j.gradle.model.Descriptor
import org.gradle.api.Project

internal object Wiring {

  fun apply(project: Project, selection: Selection, mirrorTestProcessors: Boolean = false) {
    val declared = Declared.modules(project)
    for (descriptor in selection.all()) {
      val module = declared.firstOrNull { it.matches(descriptor.coordinates) }
      if (descriptor.runtime && module == null) {
        Contributions.add(project, "implementation", descriptor.coordinates.notation())
      }

      wireProcessors(project, descriptor, module, mirrorTestProcessors)
    }

    for (descriptor in selection.modules) {
      val module = declared.firstOrNull { it.matches(descriptor.coordinates) }
      wireProcessors(project, descriptor, module, mirrorTestProcessors)
    }
  }

  private fun wireProcessors(
    project: Project,
    descriptor: Descriptor,
    module: ModuleRef?,
    mirrorTestProcessors: Boolean,
  ) {
    if (descriptor.mirrorProcessor) {
      val source = module ?: ModuleRef(
        descriptor.coordinates.group,
        descriptor.coordinates.name,
        descriptor.coordinates.version.takeIf { it.isNotBlank() },
        null,
      )
      Contributions.mirror(project, source, "annotationProcessor")
      if (mirrorTestProcessors) {
        Contributions.mirror(project, source, "testAnnotationProcessor")
      }
    }

    for (processor in descriptor.processors) {
      Contributions.add(project, "annotationProcessor", processor)
      if (mirrorTestProcessors) {
        Contributions.add(project, "testAnnotationProcessor", processor)
      }
    }
  }
}
