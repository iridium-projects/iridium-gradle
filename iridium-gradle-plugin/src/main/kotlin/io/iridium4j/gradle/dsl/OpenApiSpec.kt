package io.iridium4j.gradle.dsl

import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property

abstract class OpenApiSpec {

    abstract val inputSpec: RegularFileProperty
    abstract val outputDir: DirectoryProperty
    abstract val basePackage: Property<String>
    abstract val apiPackage: Property<String>
    abstract val modelPackage: Property<String>
    abstract val mode: Property<String>
    abstract val grouping: Property<String>
    abstract val interfaceSuffix: Property<String>
    abstract val generateModels: Property<Boolean>
    abstract val validation: Property<Boolean>
    abstract val openApiAnnotations: Property<Boolean>
    abstract val blocking: Property<Boolean>
    abstract val allowedRemoteHosts: ListProperty<String>
    abstract val downloadTimeoutSeconds: Property<Int>

    init {
        mode.convention("server")
        grouping.convention("tag")
        interfaceSuffix.convention("Api")
        generateModels.convention(true)
        validation.convention(true)
        openApiAnnotations.convention(false)
        blocking.convention(false)
        allowedRemoteHosts.convention(emptyList())
        downloadTimeoutSeconds.convention(15)
    }
}
