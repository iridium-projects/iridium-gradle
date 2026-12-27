package io.iridium4j.gradle.dsl

import org.gradle.api.provider.Property

abstract class TestSpec {
    abstract val enabled: Property<Boolean>
    abstract val useJUnitPlatform: Property<Boolean>
    abstract val mirrorProcessors: Property<Boolean>

    init {
        enabled.convention(true)
        useJUnitPlatform.convention(true)
        mirrorProcessors.convention(false)
    }
}
