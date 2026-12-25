package io.iridium4j.gradle.resolve

import io.iridium4j.gradle.model.Coordinates
import io.iridium4j.gradle.model.Descriptor
import io.iridium4j.gradle.model.Kind
import io.iridium4j.gradle.model.Slots

internal object Defaults {

    fun components(version: String): List<Descriptor> {
        return listOf(
            Descriptor(
                kind = Kind.COMPONENT,
                coordinates = Coordinates("io.iridium4j", "iridium-netty-websocket", version),
                provides = Slots.WEBSOCKET,
                processors = emptyList(),
                mirrorProcessor = false,
                runtime = true,
            ),
            Descriptor(
                kind = Kind.COMPONENT,
                coordinates = Coordinates("io.iridium4j", "iridium-web-undertow", version),
                provides = Slots.WEB_SERVER,
                processors = emptyList(),
                mirrorProcessor = false,
                runtime = true,
            ),
            Descriptor(
                kind = Kind.COMPONENT,
                coordinates = Coordinates("io.iridium4j", "iridium-json-avaje", version),
                provides = Slots.JSON,
                processors = listOf("io.avaje:avaje-jsonb-generator"),
                mirrorProcessor = true,
                runtime = true,
            ),
            Descriptor(
                kind = Kind.COMPONENT,
                coordinates = Coordinates("io.iridium4j", "iridium-xml-jackson", version),
                provides = Slots.XML,
                processors = emptyList(),
                mirrorProcessor = true,
                runtime = true,
            ),
        )
    }

    fun extensions(version: String): List<Descriptor> {
        return emptyList()
    }
}
