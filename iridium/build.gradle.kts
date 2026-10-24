plugins {
    `java-library`
    `maven-publish`
}

group = "cc.asylum"
version = providers.gradleProperty("releaseVersion").getOrElse("0.0.1")

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
    withSourcesJar()
}

repositories {
    maven {
        url = uri("https://nexus.int.yyuh.de/repository/maven-public")
    }
    maven {
        url = uri("https://nexus.int.yyuh.de/repository/maven-snapshots")
    }
    mavenCentral()
    maven {
        url = uri("https://maven.iridium4j.io/releases")
    }
    if (rootDir.name != "iridium") {
        mavenLocal()
    }
}

dependencies {
    api(libs.iridium.web)
    api(libs.iridium.log)
    api(libs.iridium.codegen)
    api(libs.iridium.config)
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])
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
