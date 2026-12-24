package cc.asylum.iridium.gradle.dsl

import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty

abstract class ValidationSpec {

    abstract val enabled: Property<Boolean>
    abstract val failOnError: Property<Boolean>
    abstract val failOnWarning: Property<Boolean>
    abstract val checkConfig: Property<Boolean>
    abstract val checkComponents: Property<Boolean>
    abstract val checkBeans: Property<Boolean>
    abstract val includeEnvironment: Property<Boolean>
    abstract val profiles: ListProperty<String>
    abstract val ignoredConfigKeys: SetProperty<String>
    abstract val properties: MapProperty<String, String>
    abstract val reportFile: RegularFileProperty

    init {
        enabled.convention(true)
        failOnError.convention(true)
        failOnWarning.convention(false)
        checkConfig.convention(true)
        checkComponents.convention(true)
        checkBeans.convention(true)
        includeEnvironment.convention(true)
        profiles.convention(emptyList())
        ignoredConfigKeys.convention(emptySet())
        properties.convention(emptyMap())
    }

    fun profile(vararg names: String) {
        profiles.addAll(names.filter { it.isNotBlank() })
    }

    fun ignoreConfigKeys(vararg keys: String) {
        ignoredConfigKeys.addAll(keys.filter { it.isNotBlank() })
    }

    fun property(key: String, value: String) {
        properties.put(key, value)
    }
}
