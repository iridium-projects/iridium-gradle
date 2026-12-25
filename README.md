# iridium-gradle

Gradle plugin and the `iridium` aggregator for the framework.

```kotlin
plugins {
    id("io.iridium4j") version "27.0.0"
}
```

The plugin applies `application` and defaults `mainClass` to `io.iridium4j.Main`, so no bootstrap class is needed. Override `mainClass` only if you want a different entry point. Host and port come from `iridium.server.host` and `iridium.server.port` in `application.yml` (defaults `0.0.0.0` and `8080`).

Compile-time wiring. Components fill framework slots first, then extensions are applied. Nothing is selected at runtime.

## Components

Pluggable implementations the framework needs (web server, JSON, …). Apply `io.iridium4j.component` in a normal Java project:

```kotlin
plugins {
    id("io.iridium4j.component")
}

iridiumComponent {
    provides.set("web-server")
}
```

The plugin writes `META-INF/iridium/component.properties` into the JAR. The app plugin reads that at compile time.

Default slots when nothing else is declared: Undertow (`web-server`), Avaje JSON (`json`), and Jackson XML (`xml`). Another implementation of the same slot replaces the default. Two declared providers of one slot fail the build.

```kotlin
dependencies {
    implementation("io.iridium4j:iridium-web-jetty")
}
```

## Extensions

Optional modules (OpenAPI, data, …). Apply `io.iridium4j.extension` in a normal Java project. Authors do not write Gradle plugins.

```kotlin
plugins {
    id("io.iridium4j.extension")
}

iridiumExtension {
    processors.add("org.babyfish.jimmer:jimmer-apt")
}
```

That pulls in the Iridium BOM, `iridium-core`, and the annotation processors. Opt in from an app with a normal dependency:

```kotlin
dependencies {
    implementation("io.iridium4j:iridium-openapi")
}
```

The app plugin mirrors the extension onto `annotationProcessor` and adds any extra processors from the descriptor.
