package cc.asylum.iridium.gradle.dsl

import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty

abstract class ExtensionsSpec {

    abstract val useDefaults: Property<Boolean>
    abstract val defaults: ListProperty<String>
    abstract val disabled: SetProperty<String>
    abstract val enabled: ListProperty<String>

    init {
        useDefaults.convention(true)
        defaults.convention(emptyList())
        disabled.convention(emptySet())
        enabled.convention(emptyList())
    }

    fun disable(vararg modules: String) {
        disabled.addAll(*modules)
    }

    fun enable(notation: String) {
        enabled.add(notation)
    }
}
