plugins {
    `version-catalog`
    `maven-publish`
}

group = "io.iridium4j"
version = providers.gradleProperty("releaseVersion").getOrElse(libs.versions.iridium.gradle.get())

catalog {
    versionCatalog {
        from(files("../gradle/libs.versions.toml"))
    }
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["versionCatalog"])
        }
    }
    repositories {
        maven {
            name = "artifacts"
            url = uri(
                if (version.toString().endsWith("-SNAPSHOT")) {
                    "https://artifacts.int.yyuh.de/repository/maven-snapshots"
                } else {
                    "https://artifacts.int.yyuh.de/repository/maven-releases"
                },
            )
            credentials(PasswordCredentials::class) {
                username = providers.gradleProperty("artifactsUsername")
                    .orElse(providers.gradleProperty("nexusUsername"))
                    .orElse(providers.environmentVariable("ARTIFACTS_USERNAME"))
                    .orNull
                password = providers.gradleProperty("artifactsPassword")
                    .orElse(providers.gradleProperty("nexusPassword"))
                    .orElse(providers.environmentVariable("ARTIFACTS_PASSWORD"))
                    .orNull
            }
        }
    }
}
