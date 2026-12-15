package cc.asylum.iridium.gradle.dsl

import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property

abstract class DevSpec {

    abstract val hotReload: Property<Boolean>
    abstract val restartOnSchemaChange: Property<Boolean>
    abstract val watchDirs: ConfigurableFileCollection
    abstract val port: Property<Int>
    abstract val host: Property<String>
    abstract val debug: Property<Boolean>
    abstract val debugPort: Property<Int>
    abstract val jvmArgs: ListProperty<String>
    abstract val args: ListProperty<String>

    init {
        hotReload.convention(true)
        restartOnSchemaChange.convention(true)
        debug.convention(false)
        debugPort.convention(5005)
        jvmArgs.convention(emptyList())
        args.convention(emptyList())
    }
}
