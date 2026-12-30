package io.iridium4j.gradle.author

import io.iridium4j.gradle.IridiumVersions
import io.iridium4j.gradle.dependency.Contributions
import io.iridium4j.gradle.model.Kind
import io.iridium4j.gradle.resolve.FrameworkProcessors
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.jvm.toolchain.JavaLanguageVersion

abstract class AuthorPlugin(private val kind: Kind) : Plugin<Project> {

    private companion object {
        const val LOMBOK = "org.projectlombok:lombok"
    }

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
            val moduleArg = "-Airidium.codegen.module=${project.group}:${project.path}:${project.name}"
            project.tasks.withType(JavaCompile::class.java).configureEach {
                if (options.compilerArgs.none { it.startsWith("-Airidium.codegen.module=") }) {
                    options.compilerArgs.add(moduleArg)
                }
            }
            addFramework(project, spec)
        }

        val descriptorKind = kind
        val generate = project.tasks.register("generateIridiumDescriptor", DescriptorTask::class.java) {
            this.kind.set(descriptorKind)
            moduleGroup.set(project.provider { project.group.toString() })
            moduleName.set(project.provider { project.name })
            moduleVersion.set(project.provider { project.version.toString() })
            provides.set(spec.provides)
            requires.set(spec.requires)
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
        val platform = project.dependencies.platform("io.iridium4j:iridium-platform:$platformVersion")

        project.dependencies.add("api", platform)
        project.dependencies.add("annotationProcessor", platform)
        project.dependencies.add("testImplementation", platform)
        project.dependencies.add("testAnnotationProcessor", platform)

        val frameworkModules = frameworkModules(spec)
        project.dependencies.add("api", "io.iridium4j:iridium-core")
        project.dependencies.add("api", "io.iridium4j:iridium-event")
        project.dependencies.add("api", "io.iridium4j:iridium-config")
        project.dependencies.add("api", "io.iridium4j:iridium-log")
        for (module in frameworkModules) {
            Contributions.add(project, "api", module)
        }

        Contributions.add(project, "compileOnly", LOMBOK)
        Contributions.add(project, "annotationProcessor", LOMBOK)
        Contributions.add(project, "testCompileOnly", LOMBOK)
        Contributions.add(project, "testAnnotationProcessor", LOMBOK)

        Contributions.add(project, "compileOnly", FrameworkProcessors.CODEGEN)
        Contributions.add(project, "testCompileOnly", FrameworkProcessors.CODEGEN)

        val baseProcessors = FrameworkProcessors.coordinates(names = FrameworkProcessors.CORE_NAMES) + frameworkModules
        for (processor in baseProcessors) {
            Contributions.add(project, "annotationProcessor", processor)
            Contributions.add(project, "testAnnotationProcessor", processor)
        }

        for (processor in spec.processors.get()) {
            Contributions.add(project, "testAnnotationProcessor", processor)
        }

        if (spec.mirrorProcessor.get()) {
            val testAp = project.configurations.findByName("testAnnotationProcessor")
            val alreadySelf = testAp?.dependencies?.any { dependency ->
                dependency is ProjectDependency && dependency.path == project.path
            } == true
            if (!alreadySelf) {
                project.dependencies.add("testAnnotationProcessor", project)
            }
        }

        project.tasks.named("compileTestJava", JavaCompile::class.java).configure {
            val scopeArg = "-Airidium.codegen.scope=test"
            if (scopeArg !in options.compilerArgs) {
                options.compilerArgs.add(scopeArg)
            }
        }
    }

    private fun frameworkModules(spec: AuthorSpec): List<String> {
        val modules = LinkedHashSet<String>()
        val provided = spec.provides.orNull
        val providedModule = FrameworkProcessors.forSlot(provided)
        if (providedModule != null) {
            modules.add(providedModule)
        } else if (kind == Kind.EXTENSION) {
            modules.add("io.iridium4j:iridium-web")
            modules.add("io.iridium4j:iridium-serialization")
            modules.add("io.iridium4j:iridium-validation")
        }

        for (slot in spec.requires.get()) {
            FrameworkProcessors.forSlot(slot)?.let(modules::add)
        }
        return modules.toList()
    }

    private fun specName(): String {
        return if (kind == Kind.COMPONENT) "iridiumComponent" else "iridiumExtension"
    }
}

class ComponentPlugin : AuthorPlugin(Kind.COMPONENT)

class ExtensionPlugin : AuthorPlugin(Kind.EXTENSION)
