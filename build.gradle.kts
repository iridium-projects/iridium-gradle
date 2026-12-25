import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import java.io.File

group = "io.iridium4j"
version = providers.gradleProperty("releaseVersion").getOrElse(libs.versions.iridium.gradle.get())

tasks.register("pushLocal") {
    group = "iridium"
    description = "Publishes all iridium-gradle modules (conventions, catalog, platform, plugins) to Maven Local."
    dependsOn(subprojects.map { "${it.path}:publishToMavenLocal" })
}

abstract class PushWorkspaceLocalTask : DefaultTask() {

    @get:Internal
    abstract val workspaceDir: DirectoryProperty

    @get:Input
    abstract val repositories: ListProperty<String>

    @TaskAction
    fun pushAll() {
        val workspace = workspaceDir.get().asFile
        val gradleWrapper = if (System.getProperty("os.name").lowercase().contains("win")) "gradlew.bat" else "./gradlew"

        for (repo in repositories.get()) {
            val dir = File(workspace, repo)
            if (!File(dir, "settings.gradle.kts").isFile) {
                logger.lifecycle("Skipping {} (not found at {})", repo, dir)
                continue
            }

            logger.lifecycle("==> Pushing {} to Maven Local...", repo)
            val taskName = if (File(dir, "build.gradle.kts").readText().contains("pushLocal") || repo != "forgery") {
                "publishToMavenLocal"
            } else {
                "publishToMavenLocal"
            }

            val process = ProcessBuilder(gradleWrapper, taskName)
                .directory(dir)
                .inheritIO()
                .start()
            val exitCode = process.waitFor()
            if (exitCode != 0) {
                throw GradleException("Failed to push $repo to Maven Local (exit code $exitCode)")
            }
        }
        logger.lifecycle("==> All workspace repositories pushed to Maven Local.")
    }
}

val onlyFilter = providers.gradleProperty("only").orNull
    ?.split(',')
    ?.map { it.trim() }
    ?.filter { it.isNotEmpty() }
    .orEmpty()

val defaultOrder = listOf(
    "iridium-gradle",
    "forgery",
    "iridium-framework",
    "iridium-web-undertow",
    "iridium-json-avaje",
    "iridium-xml-jackson",
    "iridium-xml-stax",
    "iridium-openapi",
    "iridium-data-jimmer",
    "iridium-actuator",
)

tasks.register<PushWorkspaceLocalTask>("pushWorkspaceLocal") {
    group = "iridium"
    description = "Publishes sibling Iridium repositories to Maven Local in dependency order."
    workspaceDir.set(layout.projectDirectory.dir(".."))
    repositories.set(
        if (onlyFilter.isEmpty()) {
            defaultOrder
        } else {
            defaultOrder.filter { repo -> onlyFilter.any { repo == it || repo == "iridium-$it" } }
        },
    )
}
