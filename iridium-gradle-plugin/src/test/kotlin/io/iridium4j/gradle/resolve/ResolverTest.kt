package io.iridium4j.gradle.resolve

import io.iridium4j.gradle.dependency.ModuleRef
import io.iridium4j.gradle.model.Coordinates
import io.iridium4j.gradle.model.Descriptor
import io.iridium4j.gradle.model.Kind
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class ResolverTest {

    @Test
    fun defaultsFillTheirSlots() {
        val selection = Resolver.resolve(
            discovered = listOf(webModule(), serializationModule(), openapi()),
            declared = emptyList(),
            defaultComponents = defaults(),
        )

        assertEquals(
            listOf(
                "io.iridium4j:iridium-web-undertow:0.0.1",
                "io.iridium4j:iridium-json-avaje:0.0.1",
                "io.iridium4j:iridium-xml-jackson:0.0.1",
            ),
            selection.components.map { it.coordinates.notation() },
        )
        assertEquals(
            listOf("io.iridium4j:iridium-web", "io.iridium4j:iridium-serialization"),
            selection.modules.map { it.coordinates.notation() },
        )
        assertTrue(selection.extensions.isEmpty())
    }

    @Test
    fun declaredComponentReplacesTheDefaultSlot() {
        val jetty = undertow("io.iridium4j", "iridium-web-jetty")
        val selection = Resolver.resolve(
            discovered = listOf(webModule(), serializationModule(), jetty),
            declared = listOf(ModuleRef("io.iridium4j", "iridium-web-jetty", "0.0.1", null)),
            defaultComponents = defaults(),
        )

        assertEquals(
            listOf(
                "io.iridium4j:iridium-web-jetty:0.0.1",
                "io.iridium4j:iridium-json-avaje:0.0.1",
                "io.iridium4j:iridium-xml-jackson:0.0.1",
            ),
            selection.components.map { it.coordinates.notation() },
        )
    }

    @Test
    fun disabledSlotDropsDefaultComponent() {
        val selection = Resolver.resolve(
            discovered = listOf(webModule(), serializationModule()),
            declared = emptyList(),
            defaultComponents = defaults(),
            disabledSlots = setOf("xml"),
        )

        assertEquals(
            listOf(
                "io.iridium4j:iridium-web-undertow:0.0.1",
                "io.iridium4j:iridium-json-avaje:0.0.1",
            ),
            selection.components.map { it.coordinates.notation() },
        )
    }

    @Test
    fun extensionsAreOptInByDefault() {
        val declared = listOf(ModuleRef("io.iridium4j", "iridium-openapi", "0.0.1", null))
        val selection = Resolver.resolve(
            discovered = listOf(openapi()),
            declared = declared,
            defaultComponents = listOf(json()),
        )

        assertEquals(
            listOf("io.iridium4j:iridium-openapi:0.0.1"),
            selection.extensions.map { it.coordinates.notation() },
        )
    }

    @Test
    fun defaultExtensionsCanBeDisabledOrOverridden() {
        val customOpenApi = Descriptor(
            Kind.EXTENSION,
            Coordinates("io.iridium4j", "iridium-openapi", "0.2.0"),
            null,
            emptyList(),
            true,
            true,
        )
        val actuator = Descriptor(
            Kind.EXTENSION,
            Coordinates("io.iridium4j", "iridium-actuator", "0.0.1"),
            null,
            emptyList(),
            false,
            true,
        )

        val selection = Resolver.resolve(
            discovered = listOf(customOpenApi),
            declared = listOf(ModuleRef("io.iridium4j", "iridium-openapi", "0.2.0", null)),
            defaultComponents = emptyList(),
            defaultExtensions = listOf(openapi(), actuator),
            disabledExtensions = setOf("iridium-actuator"),
        )

        assertEquals(
            listOf("io.iridium4j:iridium-openapi:0.2.0"),
            selection.extensions.map { it.coordinates.notation() },
        )
    }

    @Test
    fun twoDeclaredProvidersOfTheSameSlotFail() {
        val jetty = undertow("io.iridium4j", "iridium-web-jetty")
        val declared = listOf(
            ModuleRef("io.iridium4j", "iridium-web-undertow", "0.0.1", null),
            ModuleRef("io.iridium4j", "iridium-web-jetty", "0.0.1", null),
        )

        val failure = assertThrows<IllegalStateException> {
            Resolver.resolve(
                discovered = listOf(undertow(), jetty),
                declared = declared,
                defaultComponents = emptyList(),
            )
        }

        assertTrue(failure.message!!.contains("web-server"))
    }

    @Test
    fun versionlessModuleRefProducesGroupAndNameNotation() {
        val ref = ModuleRef("io.iridium4j", "iridium-openapi", null, null)
        assertEquals("io.iridium4j:iridium-openapi", ref.notation())
    }

    @Test
    fun declaredWebsocketComponentIsSelectedAlongsideDefaults() {
        val ws = websocket("iridium-netty-websocket")
        val selection = Resolver.resolve(
            discovered = listOf(webModule(), serializationModule(), ws),
            declared = listOf(ModuleRef("io.iridium4j", "iridium-netty-websocket", "0.0.1", null)),
            defaultComponents = defaults(),
        )

        assertEquals(
            listOf(
                "io.iridium4j:iridium-netty-websocket:0.0.1",
                "io.iridium4j:iridium-web-undertow:0.0.1",
                "io.iridium4j:iridium-json-avaje:0.0.1",
                "io.iridium4j:iridium-xml-jackson:0.0.1",
            ),
            selection.components.map { it.coordinates.notation() },
        )
    }

    @Test
    fun twoDeclaredWebsocketProvidersFail() {
        val netty = websocket("iridium-netty-websocket")
        val other = websocket("iridium-other-websocket")
        val declared = listOf(
            ModuleRef("io.iridium4j", "iridium-netty-websocket", "0.0.1", null),
            ModuleRef("io.iridium4j", "iridium-other-websocket", "0.0.1", null),
        )

        val failure = assertThrows<IllegalStateException> {
            Resolver.resolve(
                discovered = listOf(netty, other),
                declared = declared,
                defaultComponents = defaults(),
            )
        }

        assertTrue(failure.message!!.contains("websocket"))
    }

    @Test
    fun onlyRequiredDefaultComponentsAreWired() {
        val noneRequired = Resolver.resolve(
            discovered = emptyList(),
            declared = emptyList(),
            defaultComponents = Defaults.components("0.0.1"),
        )
        assertTrue(noneRequired.components.isEmpty())

        val serializationOnly = Resolver.resolve(
            discovered = listOf(serializationModule()),
            declared = emptyList(),
            defaultComponents = Defaults.components("0.0.1"),
        )
        assertEquals(
            listOf(
                "io.iridium4j:iridium-json-avaje:0.0.1",
                "io.iridium4j:iridium-xml-jackson:0.0.1",
            ),
            serializationOnly.components.map { it.coordinates.notation() },
        )
    }

    @Test
    fun moduleDescriptorActivatesDefaultWebsocketComponent() {
        val wsModule = wsModule()

        val withoutWs = Resolver.resolve(
            discovered = listOf(webModule(), serializationModule()),
            declared = emptyList(),
            defaultComponents = Defaults.components("0.0.1"),
        )
        assertEquals(
            listOf(
                "io.iridium4j:iridium-web-undertow:0.0.1",
                "io.iridium4j:iridium-json-avaje:0.0.1",
                "io.iridium4j:iridium-xml-jackson:0.0.1",
            ),
            withoutWs.components.map { it.coordinates.notation() },
        )

        val withWs = Resolver.resolve(
            discovered = listOf(webModule(), serializationModule(), wsModule),
            declared = emptyList(),
            defaultComponents = Defaults.components("0.0.1"),
        )
        assertEquals(
            listOf(
                "io.iridium4j:iridium-netty-websocket:0.0.1",
                "io.iridium4j:iridium-web-undertow:0.0.1",
                "io.iridium4j:iridium-json-avaje:0.0.1",
                "io.iridium4j:iridium-xml-jackson:0.0.1",
            ),
            withWs.components.map { it.coordinates.notation() },
        )
        assertTrue(withWs.modules.contains(wsModule))

        val custom = websocket("iridium-other-websocket")
        val replaced = Resolver.resolve(
            discovered = listOf(webModule(), serializationModule(), wsModule, custom),
            declared = listOf(ModuleRef("io.iridium4j", "iridium-other-websocket", "0.0.1", null)),
            defaultComponents = Defaults.components("0.0.1"),
        )
        assertEquals(
            listOf(
                "io.iridium4j:iridium-other-websocket:0.0.1",
                "io.iridium4j:iridium-web-undertow:0.0.1",
                "io.iridium4j:iridium-json-avaje:0.0.1",
                "io.iridium4j:iridium-xml-jackson:0.0.1",
            ),
            replaced.components.map { it.coordinates.notation() },
        )

        val disabled = Resolver.resolve(
            discovered = listOf(webModule(), serializationModule(), wsModule),
            declared = emptyList(),
            defaultComponents = Defaults.components("0.0.1"),
            disabledSlots = setOf("websocket"),
        )
        assertEquals(
            listOf(
                "io.iridium4j:iridium-web-undertow:0.0.1",
                "io.iridium4j:iridium-json-avaje:0.0.1",
                "io.iridium4j:iridium-xml-jackson:0.0.1",
            ),
            disabled.components.map { it.coordinates.notation() },
        )
        assertTrue(disabled.modules.contains(wsModule))
    }

    @Test
    fun extensionRequiresActivatesDefaultComponent() {
        val wsExtension = Descriptor(
            Kind.EXTENSION,
            Coordinates("io.iridium4j", "iridium-realtime", "0.0.1"),
            null,
            emptyList(),
            true,
            true,
            requires = listOf("websocket"),
        )
        val selection = Resolver.resolve(
            discovered = listOf(wsExtension),
            declared = listOf(ModuleRef("io.iridium4j", "iridium-realtime", "0.0.1", null)),
            defaultComponents = Defaults.components("0.0.1"),
        )
        assertEquals(
            listOf("io.iridium4j:iridium-netty-websocket:0.0.1"),
            selection.components.map { it.coordinates.notation() },
        )
    }

    private fun webModule(): Descriptor = module("iridium-web", listOf("web-server"))

    private fun serializationModule(): Descriptor = module("iridium-serialization", listOf("json", "xml"))

    private fun wsModule(): Descriptor = module("iridium-ws", listOf("websocket"))

    private fun module(name: String, requires: List<String>): Descriptor {
        return Descriptor(
            Kind.MODULE,
            Coordinates("io.iridium4j", name, ""),
            null,
            emptyList(),
            true,
            false,
            requires = requires,
        )
    }

    private fun defaults(): List<Descriptor> = listOf(undertow(), json(), xml())

    private fun undertow(group: String = "io.iridium4j", name: String = "iridium-web-undertow"): Descriptor {
        return Descriptor(Kind.COMPONENT, Coordinates(group, name, "0.0.1"), "web-server", emptyList(), false, true)
    }

    private fun json(name: String = "iridium-json-avaje"): Descriptor {
        return Descriptor(
            Kind.COMPONENT,
            Coordinates("io.iridium4j", name, "0.0.1"),
            "json",
            listOf("io.avaje:avaje-jsonb-generator"),
            true,
            true,
        )
    }

    private fun xml(name: String = "iridium-xml-jackson"): Descriptor {
        return Descriptor(
            Kind.COMPONENT,
            Coordinates("io.iridium4j", name, "0.0.1"),
            "xml",
            emptyList(),
            true,
            true,
        )
    }

    private fun websocket(name: String): Descriptor {
        return Descriptor(
            Kind.COMPONENT,
            Coordinates("io.iridium4j", name, "0.0.1"),
            "websocket",
            emptyList(),
            false,
            true,
        )
    }

    private fun openapi(): Descriptor {
        return Descriptor(Kind.EXTENSION, Coordinates("io.iridium4j", "iridium-openapi", "0.0.1"), null, emptyList(), true, true)
    }
}
