plugins {
    `java-platform`
    `maven-publish`
}

group = "io.iridium4j"
version = providers.gradleProperty("releaseVersion").getOrElse(libs.versions.iridium.gradle.get())

javaPlatform {
    allowDependencies()
}

dependencies {
    api(platform(libs.iridium.bom))
    api(platform(libs.jackson.bom))

    constraints {
        api(libs.iridium)
        api(libs.iridium.core)
        api(libs.iridium.web)
        api(libs.iridium.log)
        api(libs.iridium.codegen)
        api(libs.iridium.config)
        api(libs.iridium.validation)
        api(libs.iridium.serialization)
        api(libs.iridium.ws)
        api(libs.iridium.event)
        api(libs.iridium.messaging)
        api(libs.iridium.security)
        api(libs.iridium.cache)
        api(libs.iridium.test)
        api(libs.iridium.hot.reloading)
        api(libs.iridium.bean.graph)
        api(libs.iridium.build.validator)
        api(libs.iridium.openapi.generator)

        api(libs.iridium.web.undertow)
        api(libs.iridium.json.avaje)
        api(libs.iridium.xml.jackson)
        api(libs.iridium.xml.stax)
        api(libs.iridium.websocket.netty)
        api(libs.iridium.openapi)
        api(libs.iridium.actuator)
        api(libs.iridium.data.jimmer)

        api(libs.forgery.jodist)
        api(libs.lombok)
        api(libs.slf4j.api)
        api(libs.slf4j.jul)
        api(libs.log4j.api)
        api(libs.log4j.core)
        api(libs.log4j.slf4j2.impl)
        api(libs.snakeyaml)
        api(libs.undertow.core)
        api(libs.avaje.jsonb)
        api(libs.avaje.jsonb.generator)
        api(libs.jackson.dataformat.xml)
        api(libs.jackson.databind)
        api(libs.swagger.core)
        api(libs.swagger.parser.v3)
        api(libs.commons.lang3)
        api(libs.jimmer.sql)
        api(libs.jimmer.apt)
        api(libs.hikaricp)
        api(libs.archunit.junit5)
        api(libs.jctools)
        api(libs.jmh.core)
        api(libs.jmh.generator)
        api(libs.picocli)
        api(libs.netty.codec.http)
        api(libs.junit.jupiter)
        api(libs.mockito.core)
        api(libs.mockito.junit.jupiter)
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
