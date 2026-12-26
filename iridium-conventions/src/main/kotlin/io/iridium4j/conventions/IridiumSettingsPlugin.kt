package io.iridium4j.conventions

import org.gradle.api.Plugin
import org.gradle.api.initialization.Settings
import org.gradle.api.initialization.resolve.RepositoriesMode

class IridiumSettingsPlugin : Plugin<Settings> {

    override fun apply(settings: Settings) {
        if (!settings.plugins.hasPlugin("org.gradle.toolchains.foojay-resolver-convention")) {
            settings.pluginManager.apply("org.gradle.toolchains.foojay-resolver-convention")
        }

        val useLocal = isLocalEnabled(settings)
        val catalogVersion = settings.providers.gradleProperty("iridium.catalog.version")
            .orElse(ConventionVersions.IRIDIUM_GRADLE)
            .get()

        settings.dependencyResolutionManagement {
            repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
            repositories {
                if (useLocal) {
                    mavenLocal()
                }
                mavenCentral()
            }

            versionCatalogs {
                if (findByName("iridiumLibs") == null) {
                    create("iridiumLibs") {
                        from("io.iridium4j:iridium-catalog:$catalogVersion")
                    }
                }
            }
        }

        settings.gradle.lifecycle.beforeProject {
            val project = this
            pluginManager.withPlugin("java") {
                LombokSupport.applyTo(project)
            }
        }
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
