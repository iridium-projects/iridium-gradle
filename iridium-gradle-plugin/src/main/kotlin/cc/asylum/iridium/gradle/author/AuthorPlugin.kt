package cc.asylum.iridium.gradle.author

import cc.asylum.iridium.gradle.IridiumVersions
import cc.asylum.iridium.gradle.model.Kind
import cc.asylum.iridium.gradle.model.Slots
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.jvm.toolchain.JavaLanguageVersion

abstract class AuthorPlugin(private val kind: Kind) : Plugin<Project> {

    override fun apply(project: Project) {
        project.pluginManager.apply("java-library")

        project.extensions.getByType(JavaPluginExtension::class.java).apply {
            toolchain.languageVersion.set(JavaLanguageVersion.of(25))
        }

        project.tasks.withType(JavaCompile::class.java).configureEach {
            options.encoding = "UTF-8"
            if ("-parameters" !in options.compilerArgs) {
                options.compilerArgs.add("-parameters")
            }
        }

        val spec = project.extensions.create(specName(), AuthorSpec::class.java, project)
        spec.mirrorProcessor.convention(kind == Kind.EXTENSION)

        project.afterEvaluate {
            addFramework(project, spec)
        }

        val descriptorKind = kind
        val generate = project.tasks.register("generateIridiumDescriptor", DescriptorTask::class.java) {
            this.kind.set(descriptorKind)
            moduleGroup.set(project.provider { project.group.toString() })
            moduleName.set(project.provider { project.name })
            moduleVersion.set(project.provider { project.version.toString() })
            provides.set(spec.provides)
            processors.set(spec.processors)
            mirrorProcessor.set(spec.mirrorProcessor)
            runtime.set(spec.runtime)
            outputDirectory.set(project.layout.buildDirectory.dir("generated/iridium-descriptor"))
        }

        project.extensions.getByType(JavaPluginExtension::class.java)
            .sourceSets
            .getByName("main")
            .resources
            .srcDir(generate.flatMap { it.outputDirectory })
    }

    private fun addFramework(project: Project, spec: AuthorSpec) {
        val platformVersion = IridiumVersions.platformOf(project)
        val platform = project.dependencies.platform("cc.asylum:iridium-platform:$platformVersion")

        project.dependencies.add("api", platform)
        project.dependencies.add("annotationProcessor", platform)
        project.dependencies.add("testImplementation", platform)

        val frameworkModules = frameworkModules(spec)
        project.dependencies.add("api", "cc.asylum:iridium-core")
        project.dependencies.add("api", "cc.asylum:iridium-event")
        project.dependencies.add("api", "cc.asylum:iridium-config")
        project.dependencies.add("api", "cc.asylum:iridium-log")
        for (module in frameworkModules) {
            project.dependencies.add("api", module)
        }

        project.dependencies.add("compileOnly", "cc.asylum:iridium-codegen")
        project.dependencies.add("annotationProcessor", "cc.asylum:iridium-codegen")
        project.dependencies.add("annotationProcessor", "cc.asylum:iridium-core")
        project.dependencies.add("annotationProcessor", "cc.asylum:iridium-event")
        project.dependencies.add("annotationProcessor", "cc.asylum:iridium-config")
        if (kind == Kind.EXTENSION) {
            project.dependencies.add("annotationProcessor", "cc.asylum:iridium-bean-graph")
        }
        for (module in frameworkModules) {
            project.dependencies.add("annotationProcessor", module)
        }
    }

    private fun frameworkModules(spec: AuthorSpec): List<String> {
        return when (spec.provides.orNull) {
            Slots.JSON, Slots.XML -> listOf("cc.asylum:iridium-serialization")
            Slots.WEB_SERVER -> listOf("cc.asylum:iridium-web")
            Slots.WEBSOCKET -> listOf("cc.asylum:iridium-ws")
            else -> if (kind == Kind.EXTENSION) {
                listOf("cc.asylum:iridium-web", "cc.asylum:iridium-serialization")
            } else {
                emptyList()
            }
        }
    }

    private fun specName(): String {
        return if (kind == Kind.COMPONENT) "iridiumComponent" else "iridiumExtension"
    }
}

class ComponentPlugin : AuthorPlugin(Kind.COMPONENT)

class ExtensionPlugin : AuthorPlugin(Kind.EXTENSION)
