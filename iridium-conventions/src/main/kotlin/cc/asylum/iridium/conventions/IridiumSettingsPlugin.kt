package cc.asylum.iridium.conventions

import org.gradle.api.Plugin
import org.gradle.api.initialization.Settings
import org.gradle.api.initialization.resolve.RepositoriesMode
import java.net.URI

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
                maven {
                    name = "iridiumReleases"
                    url = URI.create("https://maven.iridium4j.io/releases")
                }
                maven {
                    name = "artifactsPublic"
                    url = URI.create("https://artifacts.int.yyuh.de/repository/maven-public")
                }
            }

            versionCatalogs {
                if (findByName("iridiumLibs") == null) {
                    create("iridiumLibs") {
                        from("cc.asylum:iridium-catalog:$catalogVersion")
                    }
                }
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
