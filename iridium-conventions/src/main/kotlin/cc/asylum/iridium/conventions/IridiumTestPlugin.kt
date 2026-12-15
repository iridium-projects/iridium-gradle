package cc.asylum.iridium.conventions

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPlugin
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.withType
import org.gradle.language.base.plugins.LifecycleBasePlugin
import org.gradle.testing.jacoco.plugins.JacocoPluginExtension
import org.gradle.testing.jacoco.tasks.JacocoReport

class IridiumTestPlugin : Plugin<Project> {

    override fun apply(project: Project) {
        val isRootAggregator = project == project.rootProject &&
            project.subprojects.isNotEmpty() &&
            !project.file("src").isDirectory

        if (!isRootAggregator) {
            project.pluginManager.apply("java")
            project.pluginManager.apply("jacoco")
            project.extensions.getByType(JacocoPluginExtension::class.java).toolVersion =
                ConventionVersions.JACOCO

            project.dependencies {
                add("testImplementation", "org.junit.jupiter:junit-jupiter:${ConventionVersions.JUNIT}")
                add("testImplementation", "org.mockito:mockito-core:${ConventionVersions.MOCKITO}")
                add("testImplementation", "org.mockito:mockito-junit-jupiter:${ConventionVersions.MOCKITO}")
                add("testRuntimeOnly", "org.junit.platform:junit-platform-launcher")
            }

            project.tasks.withType<Test>().configureEach {
                useJUnitPlatform()
            }
            project.tasks.withType<JacocoReport>().configureEach {
                reports.xml.required.set(true)
            }
        }

        if (project == project.rootProject) {
            project.gradle.projectsEvaluated {
                val tested = (listOf(project) + project.subprojects)
                    .filter { it.plugins.hasPlugin(JavaPlugin::class.java) && it.file("src/test").isDirectory }
                    .distinct()

                if (project.tasks.findByName("covered") == null) {
                    project.tasks.register("covered") {
                        group = LifecycleBasePlugin.VERIFICATION_GROUP
                        description = "Line coverage across all modules."

                        dependsOn(tested.map { it.tasks.named("jacocoTestReport") })
                        val reports = tested.map {
                            it.layout.buildDirectory.file("reports/jacoco/test/jacocoTestReport.xml")
                        }
                        val badge = project.layout.projectDirectory.file("img/coverage.json")

                        inputs.files(reports)
                        outputs.file(badge)
                        doLast {
                            badge.asFile.parentFile.mkdirs()
                            badge.asFile.writeText(CoverageBadge.of(reports.map { it.get().asFile }))
                        }
                    }
                }
            }
        }
    }
}
