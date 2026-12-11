package cc.asylum.iridium.gradle

import cc.asylum.iridium.gradle.dependency.Declared
import cc.asylum.iridium.gradle.resolve.Defaults
import cc.asylum.iridium.gradle.resolve.Discovery
import cc.asylum.iridium.gradle.resolve.Resolver
import cc.asylum.iridium.gradle.resolve.Wiring
import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.DuplicatesStrategy
import org.gradle.api.plugins.JavaApplication
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.tasks.application.CreateStartScripts
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.jvm.toolchain.JavaLanguageVersion

class IridiumPlugin : Plugin<Project> {

  private companion object {
    const val MAIN_CLASS = "cc.asylum.iridium.Main"
  }

  override fun apply(project: Project) {
    project.pluginManager.apply("java")
    project.pluginManager.apply("application")
    project.pluginManager.apply("com.gradleup.shadow")

    project.extensions.getByType(JavaPluginExtension::class.java).toolchain {
      languageVersion.set(JavaLanguageVersion.of(25))
    }

    project.repositories.mavenCentral()
    project.repositories.maven {
      url = java.net.URI.create("https://maven.iridium4j.io/releases")
    }

    project.tasks.withType(JavaCompile::class.java).configureEach {
      options.compilerArgs.add("-parameters")
    }

    addPlatform(project)
    project.afterEvaluate {
      wire(project)
      defaultMainClass(project)
    }

    project.tasks.named("jar").configure {
      enabled = false
    }

    project.tasks.named("shadowJar", ShadowJar::class.java).configure {
      archiveClassifier.set("")
      duplicatesStrategy = DuplicatesStrategy.INCLUDE
      mergeServiceFiles()
    }

    val shadowJar = project.tasks.named("shadowJar", ShadowJar::class.java)
    project.tasks.named("startScripts", CreateStartScripts::class.java).configure {
      dependsOn(shadowJar)
      classpath = project.files(shadowJar)
    }
  }

  private fun defaultMainClass(project: Project) {
    val application = project.extensions.getByType(JavaApplication::class.java)
    if (!application.mainClass.isPresent) {
      application.mainClass.set(MAIN_CLASS)
    }
  }

  private fun wire(project: Project) {
    val version = IridiumVersions.of(project)
    val selection = Resolver.resolve(
      discovered = Discovery.load(project),
      declared = Declared.modules(project),
      defaults = Defaults.components(version),
    )
    Wiring.apply(project, selection)
  }

  private fun addPlatform(project: Project) {
    val version = IridiumVersions.of(project)
    val bom = project.dependencies.platform("cc.asylum:iridium-bom:$version")
    project.dependencies.add("implementation", bom)
    project.dependencies.add("annotationProcessor", bom)
    project.dependencies.add("implementation", "cc.asylum:iridium:$version")
    project.dependencies.add("annotationProcessor", "cc.asylum:iridium-codegen:$version")
    project.dependencies.add("annotationProcessor", "cc.asylum:iridium-core:$version")
    project.dependencies.add("annotationProcessor", "cc.asylum:iridium-web:$version")
    project.dependencies.add("annotationProcessor", "cc.asylum:iridium-config:$version")
    project.dependencies.add("annotationProcessor", "cc.asylum:iridium-serialization:$version")
    project.dependencies.add("annotationProcessor", "cc.asylum:iridium-ws:$version")
  }
}
