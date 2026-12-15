package cc.asylum.iridium.conventions

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.repositories.PasswordCredentials
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import java.net.URI

class IridiumPublishPlugin : Plugin<Project> {

    override fun apply(project: Project) {
        project.pluginManager.apply("maven-publish")

        project.group = "cc.asylum"
        val releaseVersion = project.providers.gradleProperty("releaseVersion")
            .getOrElse(ConventionVersions.IRIDIUM)
        project.version = releaseVersion

        project.pluginManager.withPlugin("java") {
            project.extensions.getByType(JavaPluginExtension::class.java).withSourcesJar()
            project.extensions.configure(PublishingExtension::class.java) {
                if (publications.findByName("maven") == null &&
                    !project.plugins.hasPlugin("java-gradle-plugin")
                ) {
                    publications.create("maven", MavenPublication::class.java) {
                        from(project.components.getByName("java"))
                    }
                }
            }
        }

        project.pluginManager.withPlugin("java-platform") {
            project.extensions.configure(PublishingExtension::class.java) {
                if (publications.findByName("maven") == null) {
                    publications.create("maven", MavenPublication::class.java) {
                        from(project.components.getByName("javaPlatform"))
                    }
                }
            }
        }

        project.extensions.configure(PublishingExtension::class.java) {
            repositories.maven {
                name = "artifacts"
                url = URI.create(
                    if (releaseVersion.endsWith("-SNAPSHOT")) {
                        "https://artifacts.int.yyuh.de/repository/maven-snapshots"
                    } else {
                        "https://artifacts.int.yyuh.de/repository/maven-releases"
                    },
                )
                credentials(PasswordCredentials::class.java) {
                    username = project.providers.gradleProperty("artifactsUsername")
                        .orElse(project.providers.gradleProperty("nexusUsername"))
                        .orElse(project.providers.environmentVariable("ARTIFACTS_USERNAME"))
                        .orNull
                    password = project.providers.gradleProperty("artifactsPassword")
                        .orElse(project.providers.gradleProperty("nexusPassword"))
                        .orElse(project.providers.environmentVariable("ARTIFACTS_PASSWORD"))
                        .orNull
                }
            }
        }

        if (project.tasks.findByName("pushLocal") == null) {
            project.tasks.register("pushLocal") {
                group = "iridium"
                description = "Publishes this project to Maven Local."
                dependsOn(project.tasks.named("publishToMavenLocal"))
            }
        }
    }
}
