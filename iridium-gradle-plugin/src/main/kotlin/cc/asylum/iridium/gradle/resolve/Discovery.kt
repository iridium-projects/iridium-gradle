package cc.asylum.iridium.gradle.resolve

import cc.asylum.iridium.gradle.IridiumVersions
import cc.asylum.iridium.gradle.author.AuthorSpec
import cc.asylum.iridium.gradle.dependency.Declared
import cc.asylum.iridium.gradle.dependency.ModuleRef
import cc.asylum.iridium.gradle.model.Coordinates
import cc.asylum.iridium.gradle.model.Descriptor
import cc.asylum.iridium.gradle.model.Kind
import org.gradle.api.Project

internal object Discovery {

    fun load(project: Project, platformVersion: String = IridiumVersions.platformOf(project)): List<Descriptor> {
        val declared = Declared.classpathModules(project)
        val descriptors = ArrayList<Descriptor>()
        for (ref in declared) {
            val target = ref.projectPath?.let { project.findProject(it) }
            if (target != null) {
                fromProject(target)?.let(descriptors::add)
            }
        }
        descriptors += fromArtifacts(project, declared, platformVersion)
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
            requires = spec.requires.get(),
        )
    }

    private fun fromArtifacts(
        project: Project,
        declared: List<ModuleRef>,
        platformVersion: String,
    ): List<Descriptor> {
        val dependencies = buildList {
            add(project.dependencies.platform("cc.asylum:iridium-platform:$platformVersion"))
            for (ref in declared) {
                val path = ref.projectPath
                if (path != null) {
                    add(project.dependencies.project(mapOf("path" to path)))
                } else {
                    val notation = ref.notation() ?: continue
                    add(project.dependencies.create(notation))
                }
            }
        }

        if (dependencies.size <= 1) {
            return emptyList()
        }

        val detached = project.configurations.detachedConfiguration(*dependencies.toTypedArray())
        val files = detached.incoming.artifactView {}.files
        return files.flatMap(DescriptorFiles::read)
    }
}
