package cc.asylum.iridium.gradle.resolve

import cc.asylum.iridium.gradle.model.Coordinates
import cc.asylum.iridium.gradle.model.Descriptor
import cc.asylum.iridium.gradle.model.Kind
import cc.asylum.iridium.gradle.model.Slots

internal object Defaults {

    fun components(version: String): List<Descriptor> {
        return listOf(
            Descriptor(
                kind = Kind.COMPONENT,
                coordinates = Coordinates("cc.asylum", "iridium-netty-websocket", version),
                provides = Slots.WEBSOCKET,
                processors = emptyList(),
                mirrorProcessor = false,
                runtime = true,
            ),
            Descriptor(
                kind = Kind.COMPONENT,
                coordinates = Coordinates("cc.asylum", "iridium-web-undertow", version),
                provides = Slots.WEB_SERVER,
                processors = emptyList(),
                mirrorProcessor = false,
                runtime = true,
            ),
            Descriptor(
                kind = Kind.COMPONENT,
                coordinates = Coordinates("cc.asylum", "iridium-json-avaje", version),
                provides = Slots.JSON,
                processors = listOf("io.avaje:avaje-jsonb-generator"),
                mirrorProcessor = true,
                runtime = true,
            ),
            Descriptor(
                kind = Kind.COMPONENT,
                coordinates = Coordinates("cc.asylum", "iridium-xml-jackson", version),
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
