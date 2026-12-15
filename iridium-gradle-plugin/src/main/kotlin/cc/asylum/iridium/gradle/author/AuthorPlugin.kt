package cc.asylum.iridium.gradle.author

import cc.asylum.iridium.gradle.IridiumVersions
import cc.asylum.iridium.gradle.model.Kind
import cc.asylum.iridium.gradle.model.Slots
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.credentials.PasswordCredentials
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.jvm.toolchain.JavaLanguageVersion

abstract class AuthorPlugin(private val kind: Kind) : Plugin<Project> {

  override fun apply(project: Project) {
    project.pluginManager.apply("java-library")
    project.pluginManager.apply("maven-publish")
    project.group = "cc.asylum"
    project.version = project.providers.gradleProperty("releaseVersion").getOrElse("0.0.1")
    project.extensions.getByType(JavaPluginExtension::class.java).apply {
      toolchain.languageVersion.set(JavaLanguageVersion.of(25))
      withSourcesJar()
    }
    project.repositories.mavenCentral()
    project.repositories.maven {
      url = java.net.URI.create("https://maven.iridium4j.io/releases")
    }
    project.tasks.withType(JavaCompile::class.java).configureEach {
      options.encoding = "UTF-8"
      options.compilerArgs.add("-parameters")
    }
    lombok(project)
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
    project.extensions.configure(PublishingExtension::class.java) {
      publications.create("maven", MavenPublication::class.java) {
        from(project.components.getByName("java"))
      }
      repositories.maven {
        name = "nexus"
        url = java.net.URI.create(
          if (project.version.toString().endsWith("-SNAPSHOT")) {
            "https://nexus.int.yyuh.de/repository/maven-snapshots"
          } else {
            "https://nexus.int.yyuh.de/repository/maven-releases"
          },
        )
        credentials(PasswordCredentials::class.java)
      }
    }
  }

  private fun lombok(project: Project) {
    project.dependencies.add("compileOnly", LOMBOK)
    project.dependencies.add("annotationProcessor", LOMBOK)
    project.dependencies.add("testCompileOnly", LOMBOK)
    project.dependencies.add("testAnnotationProcessor", LOMBOK)
  }

  private fun addFramework(project: Project, spec: AuthorSpec) {
    val version = IridiumVersions.of(project)
    val bom = project.dependencies.platform("cc.asylum:iridium-bom:$version")
    val framework = frameworkModule(spec)
    project.dependencies.add("api", bom)
    project.dependencies.add("annotationProcessor", bom)
    project.dependencies.add("api", "cc.asylum:iridium-core")
    project.dependencies.add("api", framework)
    project.dependencies.add("api", "cc.asylum:iridium-config")
    project.dependencies.add("api", "cc.asylum:iridium-log")
    project.dependencies.add("compileOnly", "cc.asylum:iridium-codegen")
    project.dependencies.add("annotationProcessor", "cc.asylum:iridium-codegen")
    project.dependencies.add("annotationProcessor", "cc.asylum:iridium-core")
    project.dependencies.add("annotationProcessor", framework)
    project.dependencies.add("annotationProcessor", "cc.asylum:iridium-config")
  }

  private fun frameworkModule(spec: AuthorSpec): String {
    return when (spec.provides.orNull) {
      Slots.JSON, Slots.XML -> "cc.asylum:iridium-serialization"
      Slots.WEB_SERVER -> "cc.asylum:iridium-web"
      Slots.WEBSOCKET -> "cc.asylum:iridium-ws"
      else -> "cc.asylum:iridium-core"
    }
  }

  private fun specName(): String {
    return if (kind == Kind.COMPONENT) "iridiumComponent" else "iridiumExtension"
  }

  private companion object {
    const val LOMBOK: String = "org.projectlombok:lombok:1.18.48"
  }
}

class ComponentPlugin : AuthorPlugin(Kind.COMPONENT)

class ExtensionPlugin : AuthorPlugin(Kind.EXTENSION)
