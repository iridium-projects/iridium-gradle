package io.iridium4j.conventions

import org.gradle.api.Plugin
import org.gradle.api.artifacts.dsl.RepositoryHandler
import org.gradle.api.initialization.Settings
import org.gradle.api.initialization.resolve.RepositoriesMode

class IridiumSettingsPlugin : Plugin<Settings> {

    override fun apply(settings: Settings) {
        if (!settings.plugins.hasPlugin("org.gradle.toolchains.foojay-resolver-convention")) {
            settings.pluginManager.apply("org.gradle.toolchains.foojay-resolver-convention")
        }

        val useLocal = isLocalEnabled(settings)
        val extraGroups = extraLocalGroups(settings)
        val catalogVersion = settings.providers.gradleProperty("iridium.catalog.version")
            .orElse(ConventionVersions.IRIDIUM_GRADLE)
            .get()

        settings.dependencyResolutionManagement {
            repositoriesMode.convention(RepositoriesMode.PREFER_SETTINGS)

            versionCatalogs {
                if (findByName("iridiumLibs") == null) {
                    create("iridiumLibs") {
                        from("io.iridium4j:iridium-catalog:$catalogVersion")
                    }
                }
            }
        }

        settings.gradle.settingsEvaluated {
            val repos = dependencyResolutionManagement.repositories
            if (repos.isEmpty()) {
                if (useLocal) {
                    addScopedMavenLocal(repos, extraGroups)
                }
                repos.mavenCentral()
            } else if (useLocal && repos.names.none { it.startsWith("MavenLocal") }) {
                addScopedMavenLocal(repos, extraGroups)
            }
        }

        settings.gradle.lifecycle.beforeProject {
            val project = this
            pluginManager.withPlugin("java") {
                LombokSupport.applyTo(project)
            }
        }
    }

    private fun addScopedMavenLocal(
        repoHandler: RepositoryHandler,
        extraGroups: List<String>,
    ) {
        repoHandler.mavenLocal {
            mavenContent {
                includeGroupAndSubgroups("io.iridium4j")
                includeGroupAndSubgroups("iridium")
                for (group in extraGroups) {
                    includeGroupAndSubgroups(group)
                }
            }
        }
    }

    private fun extraLocalGroups(settings: Settings): List<String> {
        return settings.providers.gradleProperty("iridium.local.groups").orNull
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
    }

    private fun isLocalEnabled(settings: Settings): Boolean {
        val explicit = settings.providers.gradleProperty("iridium.local").orNull?.trim()
        if (!explicit.isNullOrEmpty()) {
            return !explicit.equals("false", ignoreCase = true) && explicit != "0"
        }
        val ci = settings.providers.environmentVariable("CI").orNull?.trim()
        return !ci.equals("true", ignoreCase = true) && ci != "1"
    }
}
