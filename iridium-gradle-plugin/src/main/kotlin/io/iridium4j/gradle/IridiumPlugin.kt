package io.iridium4j.gradle

import io.iridium4j.gradle.dependency.Contributions
import io.iridium4j.gradle.dependency.Declared
import io.iridium4j.gradle.dsl.IridiumExtension
import io.iridium4j.gradle.model.Coordinates
import io.iridium4j.gradle.model.Descriptor
import io.iridium4j.gradle.model.Kind
import io.iridium4j.gradle.resolve.Defaults
import io.iridium4j.gradle.resolve.Discovery
import io.iridium4j.gradle.resolve.RegistrarCollisionChecker
import io.iridium4j.gradle.resolve.Resolver
import io.iridium4j.gradle.resolve.Selection
import io.iridium4j.gradle.resolve.Wiring
import io.iridium4j.gradle.task.IridiumBeanGraphTask
import io.iridium4j.gradle.task.IridiumDevTask
import io.iridium4j.gradle.task.IridiumInfoTask
import io.iridium4j.gradle.task.IridiumOpenApiGenerateTask
import io.iridium4j.gradle.task.IridiumValidateTask
import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.DuplicatesStrategy
import org.gradle.api.plugins.JavaApplication
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.tasks.application.CreateStartScripts
import org.gradle.api.tasks.bundling.Jar
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.api.tasks.testing.Test
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.jvm.toolchain.JavaToolchainService

class IridiumPlugin : Plugin<Project> {

    private companion object {
        const val MAIN_CLASS = "io.iridium4j.Main"
        const val DEV_AGENT_CONFIG = "iridiumDevAgent"
        const val BEAN_GRAPH_TOOL_CONFIG = "iridiumBeanGraphTool"
        const val VALIDATOR_TOOL_CONFIG = "iridiumBuildValidatorTool"
        const val OPENAPI_GEN_TOOL_CONFIG = "iridiumOpenApiGeneratorTool"
        const val LOMBOK = "org.projectlombok:lombok"
    }

    override fun apply(project: Project) {
        project.pluginManager.apply("java")
        project.pluginManager.apply("application")
        project.pluginManager.apply("com.gradleup.shadow")

        val javaExt = project.extensions.getByType(JavaPluginExtension::class.java)
        javaExt.toolchain {
            languageVersion.set(JavaLanguageVersion.of(25))
        }

        val iridium = project.extensions.create("iridium", IridiumExtension::class.java)
        iridium.version.convention(IridiumVersions.of(project))
        iridium.platformVersion.convention(IridiumVersions.platformOf(project))
        iridium.mainClass.convention(MAIN_CLASS)

        val mainSourceSet = javaExt.sourceSets.getByName("main")
        iridium.openApi.outputDir.convention(
            project.layout.buildDirectory.dir("generated/sources/openapi/java/main"),
        )
        iridium.validation.reportFile.convention(
            project.layout.buildDirectory.file("reports/iridium/validation-report.json"),
        )
        iridium.dev.watchDirs.from(
            project.layout.buildDirectory.dir("classes/java/main"),
            project.layout.buildDirectory.dir("resources/main"),
        )

        project.tasks.withType(JavaCompile::class.java).configureEach {
            options.encoding = "UTF-8"
            if ("-parameters" !in options.compilerArgs) {
                options.compilerArgs.add("-parameters")
            }
        }

        val devAgentConfig = project.configurations.create(DEV_AGENT_CONFIG) {
            isCanBeConsumed = false
            isCanBeResolved = true
            isTransitive = false
        }

        val beanGraphToolConfig = project.configurations.create(BEAN_GRAPH_TOOL_CONFIG) {
            isCanBeConsumed = false
            isCanBeResolved = true
        }

        val validatorToolConfig = project.configurations.create(VALIDATOR_TOOL_CONFIG) {
            isCanBeConsumed = false
            isCanBeResolved = true
        }

        val openApiGenToolConfig = project.configurations.create(OPENAPI_GEN_TOOL_CONFIG) {
            isCanBeConsumed = false
            isCanBeResolved = true
        }

        val devTask = project.tasks.register("iridiumDev", IridiumDevTask::class.java) {
            group = "iridium"
            description = "Runs the Iridium application in development mode with hot reloading."
            dependsOn(project.tasks.named("classes"))

            val toolchains = project.extensions.getByType(JavaToolchainService::class.java)
            javaLauncher.set(toolchains.launcherFor(javaExt.toolchain))
            mainClass.set(iridium.mainClass)
            classpath.from(mainSourceSet.runtimeClasspath)
            agentClasspath.from(devAgentConfig)
            watchDirs.from(iridium.dev.watchDirs)
            hotReload.set(iridium.dev.hotReload)
            restartOnSchemaChange.set(iridium.dev.restartOnSchemaChange)
            host.set(iridium.dev.host)
            port.set(iridium.dev.port)
            debug.set(iridium.dev.debug)
            debugHost.set(iridium.dev.debugHost)
            debugPort.set(iridium.dev.debugPort)
            jvmArgs.set(iridium.dev.jvmArgs)
            appArgs.set(iridium.dev.args)
            workingDir.set(project.projectDir)
        }

        val infoTask = project.tasks.register("iridiumInfo", IridiumInfoTask::class.java) {
            group = "iridium"
            description = "Prints resolved Iridium version, components, extensions, and annotation processors."
            iridiumVersion.set(iridium.version)
            mainClass.set(iridium.mainClass)
            disabledSlots.set(iridium.components.disabledSlots)
            hotReloadEnabled.set(iridium.dev.hotReload)
        }

        project.tasks.register("iridiumBeanGraph", IridiumBeanGraphTask::class.java) {
            group = "iridium"
            description = "Maps all Iridium beans and their dependencies to a JSON graph and UML diagrams in the root build directory."
            dependsOn(project.tasks.named("classes"))

            val toolchains = project.extensions.getByType(JavaToolchainService::class.java)
            javaLauncher.set(toolchains.launcherFor(javaExt.toolchain))
            projectName.set(project.name)
            classpath.from(mainSourceSet.output)
            toolClasspath.from(beanGraphToolConfig)
            outputFile.convention(project.rootProject.layout.buildDirectory.file("bean-graph.json"))
            diagramFormats.convention(listOf("svg", "png"))
        }

        val validateTask = project.tasks.register("iridiumValidate", IridiumValidateTask::class.java) {
            group = "verification"
            description = "Validates Iridium configuration values, component slots, and bean graphs at build time."
            dependsOn(project.tasks.named("classes"))

            val toolchains = project.extensions.getByType(JavaToolchainService::class.java)
            javaLauncher.set(toolchains.launcherFor(javaExt.toolchain))
            projectName.set(project.name)
            appClasspath.from(mainSourceSet.runtimeClasspath)
            toolClasspath.from(validatorToolConfig)
            disabledSlots.set(iridium.components.disabledSlots)
            profiles.set(iridium.validation.profiles)
            ignoredConfigKeys.set(iridium.validation.ignoredConfigKeys)
            properties.set(iridium.validation.properties)
            includeEnvironment.set(iridium.validation.includeEnvironment)
            checkConfig.set(iridium.validation.checkConfig)
            checkComponents.set(iridium.validation.checkComponents)
            checkBeans.set(iridium.validation.checkBeans)
            failOnError.set(iridium.validation.failOnError)
            failOnWarning.set(iridium.validation.failOnWarning)
            reportFile.set(iridium.validation.reportFile)
        }

        val openApiGenTask = project.tasks.register("iridiumGenerateOpenApi", IridiumOpenApiGenerateTask::class.java) {
            group = "iridium"
            description = "Generates Iridium API interfaces and models from an OpenAPI specification."

            val toolchains = project.extensions.getByType(JavaToolchainService::class.java)
            javaLauncher.set(toolchains.launcherFor(javaExt.toolchain))
            toolClasspath.from(openApiGenToolConfig)
            inputSpec.set(iridium.openApi.inputSpec)
            outputDir.set(iridium.openApi.outputDir)
            basePackage.set(iridium.openApi.basePackage)
            apiPackage.set(iridium.openApi.apiPackage)
            modelPackage.set(iridium.openApi.modelPackage)
            mode.set(iridium.openApi.mode)
            grouping.set(iridium.openApi.grouping)
            interfaceSuffix.set(iridium.openApi.interfaceSuffix)
            generateModels.set(iridium.openApi.generateModels)
            validation.set(iridium.openApi.validation)
            openApiAnnotations.set(iridium.openApi.openApiAnnotations)
            blocking.set(iridium.openApi.blocking)
            allowedRemoteHosts.set(iridium.openApi.allowedRemoteHosts)
            downloadTimeoutSeconds.set(iridium.openApi.downloadTimeoutSeconds)
        }

        project.afterEvaluate {
            val moduleArg = "-Airidium.codegen.module=${project.group}:${project.path}:${project.name}"
            project.tasks.withType(JavaCompile::class.java).configureEach {
                if (options.compilerArgs.none { it.startsWith("-Airidium.codegen.module=") }) {
                    options.compilerArgs.add(moduleArg)
                }
            }

            addDslDeclaredDependencies(project, iridium)
            addFrameworkCore(project, iridium)

            if (iridium.dev.hotReload.get()) {
                val version = iridium.version.get()
                project.dependencies.add(DEV_AGENT_CONFIG, "io.iridium4j:iridium-hot-reloading:$version")
            }

            if (iridium.openApi.inputSpec.isPresent) {
                val version = iridium.version.get()
                val platformVersion = iridium.platformVersion.get()
                project.dependencies.add(
                    OPENAPI_GEN_TOOL_CONFIG,
                    project.dependencies.platform("io.iridium4j:iridium-platform:$platformVersion"),
                )
                project.dependencies.add(OPENAPI_GEN_TOOL_CONFIG, "io.iridium4j:iridium-openapi-generator:$version")
                mainSourceSet.java.srcDir(iridium.openApi.outputDir)
                project.tasks.named("compileJava").configure {
                    dependsOn(openApiGenTask)
                }
            }

            val selection = wire(project, iridium)
            configureApplicationAndPackaging(project, iridium)
            configureTesting(project, iridium)

            if (iridium.validation.enabled.get()) {
                for (taskName in listOf("check", "assemble", "jar", "shadowJar")) {
                    project.tasks.findByName(taskName)?.dependsOn(validateTask)
                }
            }

            infoTask.configure {
                iridiumComponents.set(
                    selection.components.map { "${it.slot() ?: "-"} -> ${it.coordinates.notation()}" },
                )
                iridiumExtensions.set(
                    selection.extensions.map { it.coordinates.notation() },
                )
                processors.set(
                    project.configurations.findByName("annotationProcessor")
                        ?.dependencies
                        ?.map { dep ->
                            if (dep.version.isNullOrBlank()) "${dep.group}:${dep.name}"
                            else "${dep.group}:${dep.name}:${dep.version}"
                        }
                        .orEmpty(),
                )
            }
        }
    }

    private fun addDslDeclaredDependencies(project: Project, iridium: IridiumExtension) {
        for (notation in iridium.components.declared.get()) {
            Contributions.add(project, "implementation", notation)
        }
        for (notation in iridium.extensionSpec.enabled.get()) {
            Contributions.add(project, "implementation", notation)
        }
    }

    private fun addFrameworkCore(project: Project, iridium: IridiumExtension) {
        val version = iridium.version.get()
        val platformVersion = iridium.platformVersion.get()
        val platform = project.dependencies.platform("io.iridium4j:iridium-platform:$platformVersion")

        project.dependencies.add("implementation", platform)
        project.dependencies.add("annotationProcessor", platform)
        project.dependencies.add("testImplementation", platform)
        project.dependencies.add("testAnnotationProcessor", platform)
        project.dependencies.add(BEAN_GRAPH_TOOL_CONFIG, platform)
        project.dependencies.add(BEAN_GRAPH_TOOL_CONFIG, "io.iridium4j:iridium-bean-graph:$version")
        project.dependencies.add(VALIDATOR_TOOL_CONFIG, platform)
        project.dependencies.add(VALIDATOR_TOOL_CONFIG, "io.iridium4j:iridium-build-validator:$version")

        // Core framework aggregator (ships all modules in iridium-framework/iridium-bom + Main)
        project.dependencies.add("implementation", "io.iridium4j:iridium:$version")

        // Compile-time Lombok support (no-op when already provided by iridium.settings or user)
        Contributions.add(project, "compileOnly", LOMBOK)
        Contributions.add(project, "annotationProcessor", LOMBOK)
        Contributions.add(project, "testCompileOnly", LOMBOK)
        Contributions.add(project, "testAnnotationProcessor", LOMBOK)

        // Compile-time codegen & framework annotation processors
        project.dependencies.add("compileOnly", "io.iridium4j:iridium-codegen:$version")
        project.dependencies.add("annotationProcessor", "io.iridium4j:iridium-codegen:$version")
        project.dependencies.add("annotationProcessor", "io.iridium4j:iridium-core:$version")
        project.dependencies.add("annotationProcessor", "io.iridium4j:iridium-event:$version")
        project.dependencies.add("annotationProcessor", "io.iridium4j:iridium-web:$version")
        project.dependencies.add("annotationProcessor", "io.iridium4j:iridium-config:$version")
        project.dependencies.add("annotationProcessor", "io.iridium4j:iridium-validation:$version")
        project.dependencies.add("annotationProcessor", "io.iridium4j:iridium-serialization:$version")
        project.dependencies.add("annotationProcessor", "io.iridium4j:iridium-bean-graph:$version")
    }

    private fun wire(project: Project, iridium: IridiumExtension): Selection {
        val version = iridium.version.get()
        val platformVersion = iridium.platformVersion.get()

        val defaultComponents = if (iridium.components.useDefaults.get()) {
            Defaults.components(version)
        } else {
            emptyList()
        }

        val customDefaultExtNotations = iridium.extensionSpec.defaults.get()
        val defaultExtensions = if (!iridium.extensionSpec.useDefaults.get()) {
            emptyList()
        } else if (customDefaultExtNotations.isNotEmpty()) {
            customDefaultExtNotations.map { parseExtensionDescriptor(it, version) }
        } else {
            Defaults.extensions(version)
        }

        val selection = Resolver.resolve(
            discovered = Discovery.load(project, platformVersion),
            declared = Declared.classpathModules(project),
            defaultComponents = defaultComponents,
            defaultExtensions = defaultExtensions,
            disabledSlots = iridium.components.disabledSlots.get(),
            disabledExtensions = iridium.extensionSpec.disabled.get(),
        )
        Wiring.apply(project, selection, mirrorTestProcessors = iridium.test.mirrorProcessors.get())

        return selection
    }

    private fun configureTesting(project: Project, iridium: IridiumExtension) {
        val version = iridium.version.get()

        if (iridium.test.useJUnitPlatform.get()) {
            project.tasks.withType(Test::class.java).configureEach {
                useJUnitPlatform()
            }
        }

        if (iridium.test.enabled.get()) {
            Contributions.add(project, "testImplementation", "io.iridium4j:iridium-test:$version")
            Contributions.add(project, "testRuntimeOnly", "org.junit.platform:junit-platform-launcher")
        }

        if (iridium.test.mirrorProcessors.get()) {
            Contributions.add(project, "testCompileOnly", "io.iridium4j:iridium-codegen:$version")
            val testProcessors = listOf(
                "io.iridium4j:iridium-codegen:$version",
                "io.iridium4j:iridium-core:$version",
                "io.iridium4j:iridium-event:$version",
                "io.iridium4j:iridium-web:$version",
                "io.iridium4j:iridium-config:$version",
                "io.iridium4j:iridium-validation:$version",
                "io.iridium4j:iridium-serialization:$version",
            )
            for (processor in testProcessors) {
                Contributions.add(project, "testAnnotationProcessor", processor)
            }
        }

        val hasIridiumTestProcessor = iridium.test.mirrorProcessors.get() ||
            project.configurations.findByName("testAnnotationProcessor")
                ?.dependencies
                ?.any { it.group == "io.iridium4j" && it.name != "iridium-platform" } == true
        if (hasIridiumTestProcessor) {
            project.tasks.named("compileTestJava", JavaCompile::class.java).configure {
                val scopeArg = "-Airidium.codegen.scope=test"
                if (scopeArg !in options.compilerArgs) {
                    options.compilerArgs.add(scopeArg)
                }
            }
        }
    }

    private fun parseExtensionDescriptor(notation: String, defaultVersion: String): Descriptor {
        val parts = notation.split(':')
        require(parts.size >= 2) { "Invalid extension notation '$notation' (expected group:name[:version])" }
        val version = parts.getOrNull(2)?.takeIf { it.isNotBlank() } ?: defaultVersion
        return Descriptor(
            kind = Kind.EXTENSION,
            coordinates = Coordinates(parts[0], parts[1], version),
            provides = null,
            processors = emptyList(),
            mirrorProcessor = true,
            runtime = true,
        )
    }

    private fun configureApplicationAndPackaging(project: Project, iridium: IridiumExtension) {
        val application = project.extensions.getByType(JavaApplication::class.java)
        if (!application.mainClass.isPresent) {
            application.mainClass.set(iridium.mainClass)
        } else {
            iridium.mainClass.set(application.mainClass)
        }

        val fatJar = iridium.packaging.fatJar.get()
        project.tasks.named("jar", Jar::class.java).configure {
            enabled = !fatJar
            exclude("META-INF/iridium/**")
        }

        val mainSourceSet = project.extensions.getByType(JavaPluginExtension::class.java)
            .sourceSets
            .getByName("main")
        val shadowScanClasspath = project.files(mainSourceSet.output.classesDirs, mainSourceSet.runtimeClasspath)

        val shadowJar = project.tasks.named("shadowJar", ShadowJar::class.java)
        shadowJar.configure {
            enabled = fatJar
            archiveClassifier.set("")
            duplicatesStrategy = DuplicatesStrategy.EXCLUDE
            filesMatching("META-INF/services/**") {
                duplicatesStrategy = DuplicatesStrategy.INCLUDE
            }
            mergeServiceFiles()
            exclude("META-INF/iridium/**")
            doFirst {
                RegistrarCollisionChecker.verifyNoCollisions(shadowScanClasspath.files)
            }
        }

        if (fatJar) {
            project.tasks.named("startScripts", CreateStartScripts::class.java).configure {
                dependsOn(shadowJar)
                classpath = project.files(shadowJar)
            }
        }
    }
}
