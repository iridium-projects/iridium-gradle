plugins {
    `kotlin-dsl`
    `java-gradle-plugin`
    `maven-publish`
    alias(libs.plugins.iridium.test)
}

group = "cc.asylum"
version = providers.gradleProperty("releaseVersion").getOrElse("0.0.1")

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

repositories {
    gradlePluginPortal()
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
    implementation(libs.shadow)
}

gradlePlugin {
    plugins {
        create("iridium") {
            id = "cc.asylum.iridium"
            implementationClass = "cc.asylum.iridium.gradle.IridiumPlugin"
        }
        create("iridiumExtension") {
            id = "iridium.extension"
            implementationClass = "cc.asylum.iridium.gradle.author.ExtensionPlugin"
        }
        create("iridiumComponent") {
            id = "iridium.component"
            implementationClass = "cc.asylum.iridium.gradle.author.ComponentPlugin"
        }
    }
}

publishing {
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
