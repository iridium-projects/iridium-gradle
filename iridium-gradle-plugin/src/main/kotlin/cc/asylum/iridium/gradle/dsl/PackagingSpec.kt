package cc.asylum.iridium.gradle.dsl

import org.gradle.api.provider.Property

abstract class PackagingSpec {

    abstract val fatJar: Property<Boolean>

    init {
        fatJar.convention(true)
    }
}
