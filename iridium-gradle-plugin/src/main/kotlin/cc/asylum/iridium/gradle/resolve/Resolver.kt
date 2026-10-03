package cc.asylum.iridium.gradle.resolve

import cc.asylum.iridium.gradle.dependency.ModuleRef
import cc.asylum.iridium.gradle.model.Descriptor
import cc.asylum.iridium.gradle.model.Kind

internal object Resolver {

  fun resolve(
    discovered: List<Descriptor>,
    declared: List<ModuleRef>,
    defaults: List<Descriptor>,
  ): Selection {
    val requested = discovered.filter { descriptor -> declared.any { it.matches(descriptor.coordinates) } }
    return Selection(
      components = pick(Kind.COMPONENT, requested, defaults),
      extensions = pick(Kind.EXTENSION, requested, emptyList()),
    )
  }

  private fun pick(
    kind: Kind,
    requested: List<Descriptor>,
    defaults: List<Descriptor>,
  ): List<Descriptor> {
    val chosen = ArrayList<Descriptor>()
    val claimed = HashSet<String>()
    for (descriptor in requested.filter { it.kind == kind }) {
      claim(descriptor, chosen, claimed)
    }

    for (descriptor in defaults.filter { it.kind == kind }) {
      val slot = descriptor.slot()
      if (slot != null && slot in claimed) {
        continue
      }
      claim(descriptor, chosen, claimed)
    }

    return chosen.distinctBy { it.coordinates.notation() }
  }

  private fun claim(descriptor: Descriptor, chosen: MutableList<Descriptor>, claimed: MutableSet<String>) {
    val slot = descriptor.slot()
    if (slot != null && !claimed.add(slot)) {
      val owner = chosen.first { it.slot() == slot }
      error(
        "iridium ${descriptor.kind.name.lowercase()}s " +
          "${owner.coordinates.notation()} and ${descriptor.coordinates.notation()} " +
          "both provide '$slot'",
      )
    }
    chosen += descriptor
  }
}
