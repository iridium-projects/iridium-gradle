package io.iridium4j.gradle.resolve

import io.iridium4j.gradle.model.Slots

internal object FrameworkProcessors {

    const val GROUP: String = "io.iridium4j"
    const val CODEGEN: String = "$GROUP:iridium-codegen"

    val CORE_NAMES: List<String> = listOf(
        "iridium-codegen",
        "iridium-core",
        "iridium-event",
        "iridium-config",
    )

    val ALL_NAMES: List<String> = listOf(
        "iridium-codegen",
        "iridium-core",
        "iridium-event",
        "iridium-config",
        "iridium-validation",
        "iridium-serialization",
        "iridium-web",
    )

    fun coordinates(version: String? = null, names: List<String> = ALL_NAMES): List<String> {
        return names.map { name ->
            if (version.isNullOrBlank()) "$GROUP:$name" else "$GROUP:$name:$version"
        }
    }

    fun forSlot(slot: String?): String? {
        return when (slot) {
            Slots.JSON, Slots.XML -> "$GROUP:iridium-serialization"
            Slots.WEB_SERVER -> "$GROUP:iridium-web"
            Slots.WEBSOCKET -> "$GROUP:iridium-ws"
            else -> null
        }
    }
}
