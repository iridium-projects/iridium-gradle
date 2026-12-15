package cc.asylum.iridium.gradle.dsl

import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty

abstract class ComponentsSpec {

    abstract val useDefaults: Property<Boolean>
    abstract val disabledSlots: SetProperty<String>
    abstract val declared: ListProperty<String>

    init {
        useDefaults.convention(true)
        disabledSlots.convention(emptySet())
        declared.convention(emptyList())
    }

    fun disable(vararg slots: String) {
        disabledSlots.addAll(*slots)
    }

    fun use(notation: String) {
        declared.add(notation)
    }
}
