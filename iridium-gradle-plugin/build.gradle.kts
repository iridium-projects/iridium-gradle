plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.sam.with.receiver)
    `java-gradle-plugin`
    `maven-publish`
}

group = "io.iridium4j"
val releaseVersion = providers.gradleProperty("releaseVersion").getOrElse(libs.versions.iridium.gradle.get())
version = releaseVersion

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

kotlin {
    compilerOptions {
        apiVersion.set(org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_2_2)
        languageVersion.set(org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_2_2)
    }
}

samWithReceiver {
    annotation("org.gradle.api.HasImplicitReceiver")
}

repositories {
    gradlePluginPortal()
    mavenCentral()
}

dependencies {
    implementation(libs.shadow)
    testImplementation(gradleTestKit())
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

val generatedManifestDir = layout.buildDirectory.dir("generated/sources/iridiumManifest/kotlin")

val generateIridiumManifest = tasks.register("generateIridiumManifest") {
    val outputDir = generatedManifestDir
    val iridiumVersion = libs.versions.iridium.asProvider().get()
    val platformVersion = releaseVersion

    inputs.property("iridiumVersion", iridiumVersion)
    inputs.property("platformVersion", platformVersion)
    outputs.dir(outputDir)

    doLast {
        val file = outputDir.get().file("io/iridium4j/gradle/IridiumManifest.kt").asFile
        file.parentFile.mkdirs()
        file.writeText(
            """
            package io.iridium4j.gradle

            internal object IridiumManifest {
                const val IRIDIUM_VERSION: String = "$iridiumVersion"
                const val PLATFORM_VERSION: String = "$platformVersion"
            }
            """.trimIndent() + "\n",
        )
    }
}

sourceSets.main {
    kotlin.srcDir(generateIridiumManifest.map { generatedManifestDir.get() })
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}

gradlePlugin {
    plugins {
        create("iridium") {
            id = "io.iridium4j"
            implementationClass = "io.iridium4j.gradle.IridiumPlugin"
        }
        create("iridiumExtension") {
            id = "io.iridium4j.extension"
            implementationClass = "io.iridium4j.gradle.author.ExtensionPlugin"
        }
        create("iridiumComponent") {
            id = "io.iridium4j.component"
            implementationClass = "io.iridium4j.gradle.author.ComponentPlugin"
        }
    }
}

publishing {
    repositories {
        maven {
            name = "artifacts"
            url = uri(
                if (releaseVersion.endsWith("-SNAPSHOT")) {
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
