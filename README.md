# iridium-gradle

Gradle plugin and the `iridium` aggregator for the framework.

```kotlin
plugins {
    id("cc.asylum.iridium") version "0.0.1"
}

application {
    mainClass = "example.Application"
}
```

Compile-time wiring. Components fill framework slots first, then extensions are applied. Nothing is selected at runtime.

## Components

Pluggable implementations the framework needs (web server, JSON, …). Apply `iridium.component` in a normal Java project:

```kotlin
plugins {
    id("iridium.component")
}

iridiumComponent {
    provides.set("web-server")
}
```

The plugin writes `META-INF/iridium/component.properties` into the JAR. The app plugin reads that at compile time.

Default slots when nothing else is declared: Undertow (`web-server`) and Avaje Jsonb (`json`). Another implementation of the same slot replaces the default. Two declared providers of one slot fail the build.

```kotlin
dependencies {
    implementation("cc.asylum:iridium-web-jetty")
}
```

## Extensions

Optional modules (OpenAPI, data, …). Apply `iridium.extension` in a normal Java project. Authors do not write Gradle plugins.

```kotlin
plugins {
    id("iridium.extension")
}

iridiumExtension {
    processors.add("org.babyfish.jimmer:jimmer-apt")
}
```

That pulls in the Iridium BOM, `iridium-core`, and the annotation processors. Opt in from an app with a normal dependency:

```kotlin
dependencies {
    implementation("cc.asylum:iridium-openapi")
}
```

The app plugin mirrors the extension onto `annotationProcessor` and adds any extra processors from the descriptor.
