package cc.asylum.iridium.gradle.resolve

import cc.asylum.iridium.gradle.dependency.ModuleRef
import cc.asylum.iridium.gradle.model.Coordinates
import cc.asylum.iridium.gradle.model.Descriptor
import cc.asylum.iridium.gradle.model.Kind
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class ResolverTest {

    @Test
    fun defaultsFillTheirSlots() {
        val selection = Resolver.resolve(
            discovered = listOf(openapi()),
            declared = emptyList(),
            defaultComponents = defaults(),
        )

        assertEquals(
            listOf(
                "cc.asylum:iridium-web-undertow:0.0.1",
                "cc.asylum:iridium-json-avaje:0.0.1",
                "cc.asylum:iridium-xml-jackson:0.0.1",
            ),
            selection.components.map { it.coordinates.notation() },
        )
        assertTrue(selection.extensions.isEmpty())
    }

    @Test
    fun declaredComponentReplacesTheDefaultSlot() {
        val jetty = undertow("cc.asylum", "iridium-web-jetty")
        val selection = Resolver.resolve(
            discovered = listOf(jetty),
            declared = listOf(ModuleRef("cc.asylum", "iridium-web-jetty", "0.0.1", null)),
            defaultComponents = defaults(),
        )

        assertEquals(
            listOf(
                "cc.asylum:iridium-web-jetty:0.0.1",
                "cc.asylum:iridium-json-avaje:0.0.1",
                "cc.asylum:iridium-xml-jackson:0.0.1",
            ),
            selection.components.map { it.coordinates.notation() },
        )
    }

    @Test
    fun disabledSlotDropsDefaultComponent() {
        val selection = Resolver.resolve(
            discovered = emptyList(),
            declared = emptyList(),
            defaultComponents = defaults(),
            disabledSlots = setOf("xml"),
        )

        assertEquals(
            listOf(
                "cc.asylum:iridium-web-undertow:0.0.1",
                "cc.asylum:iridium-json-avaje:0.0.1",
            ),
            selection.components.map { it.coordinates.notation() },
        )
    }

    @Test
    fun extensionsAreOptInByDefault() {
        val declared = listOf(ModuleRef("cc.asylum", "iridium-openapi", "0.0.1", null))
        val selection = Resolver.resolve(
            discovered = listOf(openapi()),
            declared = declared,
            defaultComponents = listOf(json()),
        )

        assertEquals(
            listOf("cc.asylum:iridium-openapi:0.0.1"),
            selection.extensions.map { it.coordinates.notation() },
        )
    }

    @Test
    fun defaultExtensionsCanBeDisabledOrOverridden() {
        val customOpenApi = Descriptor(
            Kind.EXTENSION,
            Coordinates("cc.asylum", "iridium-openapi", "0.2.0"),
            null,
            emptyList(),
            true,
            true,
        )
        val actuator = Descriptor(
            Kind.EXTENSION,
            Coordinates("cc.asylum", "iridium-actuator", "0.0.1"),
            null,
            emptyList(),
            false,
            true,
        )

        val selection = Resolver.resolve(
            discovered = listOf(customOpenApi),
            declared = listOf(ModuleRef("cc.asylum", "iridium-openapi", "0.2.0", null)),
            defaultComponents = emptyList(),
            defaultExtensions = listOf(openapi(), actuator),
            disabledExtensions = setOf("iridium-actuator"),
        )

        assertEquals(
            listOf("cc.asylum:iridium-openapi:0.2.0"),
            selection.extensions.map { it.coordinates.notation() },
        )
    }

    @Test
    fun twoDeclaredProvidersOfTheSameSlotFail() {
        val jetty = undertow("cc.asylum", "iridium-web-jetty")
        val declared = listOf(
            ModuleRef("cc.asylum", "iridium-web-undertow", "0.0.1", null),
            ModuleRef("cc.asylum", "iridium-web-jetty", "0.0.1", null),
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
        val ref = ModuleRef("cc.asylum", "iridium-openapi", null, null)
        assertEquals("cc.asylum:iridium-openapi", ref.notation())
    }

    @Test
    fun declaredWebsocketComponentIsSelectedAlongsideDefaults() {
        val ws = websocket("iridium-netty-websocket")
        val selection = Resolver.resolve(
            discovered = listOf(ws),
            declared = listOf(ModuleRef("cc.asylum", "iridium-netty-websocket", "0.0.1", null)),
            defaultComponents = defaults(),
        )

        assertEquals(
            listOf(
                "cc.asylum:iridium-netty-websocket:0.0.1",
                "cc.asylum:iridium-web-undertow:0.0.1",
                "cc.asylum:iridium-json-avaje:0.0.1",
                "cc.asylum:iridium-xml-jackson:0.0.1",
            ),
            selection.components.map { it.coordinates.notation() },
        )
    }

    @Test
    fun twoDeclaredWebsocketProvidersFail() {
        val netty = websocket("iridium-netty-websocket")
        val other = websocket("iridium-other-websocket")
        val declared = listOf(
            ModuleRef("cc.asylum", "iridium-netty-websocket", "0.0.1", null),
            ModuleRef("cc.asylum", "iridium-other-websocket", "0.0.1", null),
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

    private fun defaults(): List<Descriptor> = listOf(undertow(), json(), xml())

    private fun undertow(group: String = "cc.asylum", name: String = "iridium-web-undertow"): Descriptor {
        return Descriptor(Kind.COMPONENT, Coordinates(group, name, "0.0.1"), "web-server", emptyList(), false, true)
    }

    private fun json(name: String = "iridium-json-avaje"): Descriptor {
        return Descriptor(
            Kind.COMPONENT,
            Coordinates("cc.asylum", name, "0.0.1"),
            "json",
            listOf("io.avaje:avaje-jsonb-generator"),
            true,
            true,
        )
    }

    private fun xml(name: String = "iridium-xml-jackson"): Descriptor {
        return Descriptor(
            Kind.COMPONENT,
            Coordinates("cc.asylum", name, "0.0.1"),
            "xml",
            emptyList(),
            true,
            true,
        )
    }

    private fun websocket(name: String): Descriptor {
        return Descriptor(
            Kind.COMPONENT,
            Coordinates("cc.asylum", name, "0.0.1"),
            "websocket",
            emptyList(),
            false,
            true,
        )
    }

    private fun openapi(): Descriptor {
        return Descriptor(Kind.EXTENSION, Coordinates("cc.asylum", "iridium-openapi", "0.0.1"), null, emptyList(), true, true)
    }
}
