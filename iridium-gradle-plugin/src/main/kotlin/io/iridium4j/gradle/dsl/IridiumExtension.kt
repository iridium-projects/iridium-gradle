package io.iridium4j.gradle.dsl

import org.gradle.api.Action
import org.gradle.api.model.ObjectFactory
import org.gradle.api.provider.Property
import javax.inject.Inject

abstract class IridiumExtension @Inject constructor(
    objects: ObjectFactory,
) {

    abstract val version: Property<String>
    abstract val platformVersion: Property<String>
    abstract val mainClass: Property<String>

    val components: ComponentsSpec = objects.newInstance(ComponentsSpec::class.java)
    val extensionSpec: ExtensionsSpec = objects.newInstance(ExtensionsSpec::class.java)
    val dev: DevSpec = objects.newInstance(DevSpec::class.java)
    val packaging: PackagingSpec = objects.newInstance(PackagingSpec::class.java)
    val openApi: OpenApiSpec = objects.newInstance(OpenApiSpec::class.java)
    val validation: ValidationSpec = objects.newInstance(ValidationSpec::class.java)
    val test: TestSpec = objects.newInstance(TestSpec::class.java)

    fun components(action: Action<in ComponentsSpec>) {
        action.execute(components)
    }

    fun extensions(action: Action<in ExtensionsSpec>) {
        action.execute(extensionSpec)
    }

    fun dev(action: Action<in DevSpec>) {
        action.execute(dev)
    }

    fun packaging(action: Action<in PackagingSpec>) {
        action.execute(packaging)
    }

    fun openApi(action: Action<in OpenApiSpec>) {
        action.execute(openApi)
    }

    fun validation(action: Action<in ValidationSpec>) {
        action.execute(validation)
    }

    fun test(action: Action<in TestSpec>) {
        action.execute(test)
    }
}
