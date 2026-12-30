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
    implementation(libs.foojay.resolver)
    testImplementation(gradleTestKit())
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

val generatedVersionsDir = layout.buildDirectory.dir("generated/sources/iridiumVersions/kotlin")

val generateConventionVersions = tasks.register("generateConventionVersions") {
    val outputDir = generatedVersionsDir
    val iridiumVersion = libs.versions.iridium.asProvider().get()
    val gradleVersion = releaseVersion
    val lombokVersion = libs.versions.lombok.get()
    val junitVersion = libs.versions.junit.get()
    val mockitoVersion = libs.versions.mockito.get()
    val jacocoVersion = libs.versions.jacoco.get()

    inputs.property("iridiumVersion", iridiumVersion)
    inputs.property("gradleVersion", gradleVersion)
    inputs.property("lombokVersion", lombokVersion)
    inputs.property("junitVersion", junitVersion)
    inputs.property("mockitoVersion", mockitoVersion)
    inputs.property("jacocoVersion", jacocoVersion)
    outputs.dir(outputDir)

    doLast {
        val file = outputDir.get().file("io/iridium4j/conventions/ConventionVersions.kt").asFile
        file.parentFile.mkdirs()
        file.writeText(
            """
            package io.iridium4j.conventions

            internal object ConventionVersions {
                const val IRIDIUM: String = "$iridiumVersion"
                const val IRIDIUM_GRADLE: String = "$gradleVersion"
                const val LOMBOK: String = "$lombokVersion"
                const val JUNIT: String = "$junitVersion"
                const val MOCKITO: String = "$mockitoVersion"
                const val JACOCO: String = "$jacocoVersion"
            }
            """.trimIndent() + "\n",
        )
    }
}

sourceSets.main {
    kotlin.srcDir(generateConventionVersions.map { generatedVersionsDir.get() })
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}

gradlePlugin {
    plugins {
        create("iridiumSettings") {
            id = "iridium.settings"
            implementationClass = "io.iridium4j.conventions.IridiumSettingsPlugin"
        }
        create("iridiumJava") {
            id = "iridium.java"
            implementationClass = "io.iridium4j.conventions.IridiumJavaPlugin"
        }
        create("iridiumProcessor") {
            id = "iridium.processor"
            implementationClass = "io.iridium4j.conventions.IridiumProcessorPlugin"
        }
        create("iridiumTest") {
            id = "iridium.test"
            implementationClass = "io.iridium4j.conventions.IridiumTestPlugin"
        }
        create("iridiumPublish") {
            id = "iridium.publish"
            implementationClass = "io.iridium4j.conventions.IridiumPublishPlugin"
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
