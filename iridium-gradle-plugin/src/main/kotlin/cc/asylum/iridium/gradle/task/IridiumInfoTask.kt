package cc.asylum.iridium.gradle.task

import org.gradle.api.DefaultTask
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.TaskAction

abstract class IridiumInfoTask : DefaultTask() {

    @get:Input
    abstract val iridiumVersion: Property<String>

    @get:Input
    abstract val mainClass: Property<String>

    @get:Input
    abstract val iridiumComponents: ListProperty<String>

    @get:Input
    abstract val disabledSlots: SetProperty<String>

    @get:Input
    abstract val iridiumExtensions: ListProperty<String>

    @get:Input
    abstract val processors: ListProperty<String>

    @get:Input
    abstract val hotReloadEnabled: Property<Boolean>

    @TaskAction
    fun printInfo() {
        logger.lifecycle("Iridium Configuration")
        logger.lifecycle("  Version:    {}", iridiumVersion.get())
        logger.lifecycle("  Main class: {}", mainClass.get())
        logger.lifecycle("  Hot reload: {}", hotReloadEnabled.get())
        logger.lifecycle("  Components:")
        if (iridiumComponents.get().isEmpty()) {
            logger.lifecycle("    (none)")
        } else {
            iridiumComponents.get().forEach { logger.lifecycle("    - {}", it) }
        }
        if (disabledSlots.get().isNotEmpty()) {
            logger.lifecycle("  Disabled slots: {}", disabledSlots.get().sorted().joinToString(", "))
        }
        logger.lifecycle("  Extensions:")
        if (iridiumExtensions.get().isEmpty()) {
            logger.lifecycle("    (none)")
        } else {
            iridiumExtensions.get().forEach { logger.lifecycle("    - {}", it) }
        }
        logger.lifecycle("  Annotation processors:")
        if (processors.get().isEmpty()) {
            logger.lifecycle("    (none)")
        } else {
            processors.get().sorted().forEach { logger.lifecycle("    - {}", it) }
        }
    }
}
