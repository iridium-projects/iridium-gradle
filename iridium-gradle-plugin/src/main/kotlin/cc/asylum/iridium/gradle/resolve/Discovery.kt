package cc.asylum.iridium.gradle.resolve

import cc.asylum.iridium.gradle.IridiumVersions
import cc.asylum.iridium.gradle.author.AuthorSpec
import cc.asylum.iridium.gradle.dependency.Declared
import cc.asylum.iridium.gradle.dependency.ModuleRef
import cc.asylum.iridium.gradle.model.Coordinates
import cc.asylum.iridium.gradle.model.Descriptor
import cc.asylum.iridium.gradle.model.Kind
import org.gradle.api.Project
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.component.ProjectComponentIdentifier

internal object Discovery {

    fun load(project: Project, platformVersion: String = IridiumVersions.platformOf(project)): List<Descriptor> {
        val declared = Declared.modules(project)
        val descriptors = ArrayList<Descriptor>()
        for (ref in declared) {
            val target = ref.projectPath?.let { project.findProject(it) }
            if (target != null) {
                fromProject(target)?.let(descriptors::add)
            }
        }
        descriptors += fromArtifacts(project, declared.filter { it.projectPath == null }, platformVersion)
        return descriptors.distinctBy { it.kind to it.coordinates.notation() }
    }

    fun fromProject(project: Project): Descriptor? {
        val component = project.extensions.findByName("iridiumComponent") as? AuthorSpec
        val extension = project.extensions.findByName("iridiumExtension") as? AuthorSpec
        val spec = component ?: extension ?: return null
        val kind = if (component != null) Kind.COMPONENT else Kind.EXTENSION
        return Descriptor(
            kind = kind,
            coordinates = Coordinates(project.group.toString(), project.name, project.version.toString()),
            provides = spec.provides.orNull,
            processors = spec.processors.get(),
            mirrorProcessor = spec.mirrorProcessor.get(),
            runtime = spec.runtime.get(),
        )
    }

    private fun fromArtifacts(
        project: Project,
        declared: List<ModuleRef>,
        platformVersion: String,
    ): List<Descriptor> {
        val notations = declared.mapNotNull { ref ->
            val group = ref.group ?: return@mapNotNull null
            if (ref.version.isNullOrBlank()) "$group:${ref.name}" else "$group:${ref.name}:${ref.version}"
        }

        if (notations.isEmpty()) {
            return emptyList()
        }

        val dependencies = buildList {
            add(project.dependencies.platform("cc.asylum:iridium-platform:$platformVersion"))
            addAll(notations.map { project.dependencies.create(it) })
        }

        val detached = project.configurations.detachedConfiguration(*dependencies.toTypedArray())
        val wantedModules = declared.map { it.group to it.name }.toSet()
        val wantedNames = declared.map { it.name }.toSet()
        val files = detached.incoming.artifactView {
            componentFilter { id ->
                when (id) {
                    is ModuleComponentIdentifier -> (id.group to id.module) in wantedModules
                    is ProjectComponentIdentifier -> id.projectName in wantedNames
                    else -> false
                }
            }
        }.files
        return files.flatMap(DescriptorFiles::read)
    }
}
