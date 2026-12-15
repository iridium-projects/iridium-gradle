plugins {
    `java-platform`
    `maven-publish`
}

group = "cc.asylum"
version = providers.gradleProperty("releaseVersion").getOrElse("0.0.1")

dependencies {
    constraints {
        api(libs.iridium.core)
        api(libs.iridium.web)
        api(libs.iridium.serialization)
        api(libs.iridium.log)
        api(libs.iridium.codegen)
        api(libs.iridium.ws)
        api(libs.iridium.config)
        api(libs.iridium.web.undertow)
        api(libs.iridium.json.avaje)
        api(libs.iridium.xml.jackson)
        api(libs.iridium.data.jimmer)
        api(libs.avaje.jsonb)
        api(libs.avaje.jsonb.generator)
        api(libs.jimmer.apt)
    }
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["javaPlatform"])
        }
    }
    repositories {
        maven {
            name = "nexus"
            url = uri(
                if (version.toString().endsWith("-SNAPSHOT")) {
                    "https://nexus.int.yyuh.de/repository/maven-snapshots"
                } else {
                    "https://nexus.int.yyuh.de/repository/maven-releases"
                },
            )
            credentials(PasswordCredentials::class)
        }
    }
}
