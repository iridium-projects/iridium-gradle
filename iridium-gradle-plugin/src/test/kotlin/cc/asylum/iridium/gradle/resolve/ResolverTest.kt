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
  fun componentsFillSlotsBeforeExtensions() {
    val selection = Resolver.resolve(
      discovered = listOf(openapi()),
      declared = emptyList(),
      defaults = listOf(undertow(), json()),
    )

    assertEquals(
      listOf("cc.asylum:iridium-web-undertow:0.0.1", "io.avaje:avaje-jsonb-generator"),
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
      defaults = listOf(undertow(), json()),
    )

    assertEquals(
      listOf("cc.asylum:iridium-web-jetty:0.0.1", "io.avaje:avaje-jsonb-generator"),
      selection.components.map { it.coordinates.notation() },
    )
  }

  @Test
  fun extensionsAreOptIn() {
    val declared = listOf(ModuleRef("cc.asylum", "iridium-openapi", "0.0.1", null))
    val selection = Resolver.resolve(
      discovered = listOf(openapi()),
      declared = declared,
      defaults = listOf(json()),
    )

    assertEquals(listOf("cc.asylum:iridium-openapi:0.0.1"), selection.extensions.map { it.coordinates.notation() })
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
        defaults = emptyList(),
      )
    }

    assertTrue(failure.message!!.contains("web-server"))
  }

  private fun undertow(group: String = "cc.asylum", name: String = "iridium-web-undertow"): Descriptor {
    return Descriptor(Kind.COMPONENT, Coordinates(group, name, "0.0.1"), "web-server", emptyList(), false, true)
  }

  private fun json(): Descriptor {
    return Descriptor(
      Kind.COMPONENT,
      Coordinates("io.avaje", "avaje-jsonb-generator", ""),
      "json",
      listOf("io.avaje:avaje-jsonb-generator"),
      false,
      false,
    )
  }

  private fun openapi(): Descriptor {
    return Descriptor(Kind.EXTENSION, Coordinates("cc.asylum", "iridium-openapi", "0.0.1"), null, emptyList(), true, true)
  }
}
