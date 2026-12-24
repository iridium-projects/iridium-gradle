package cc.asylum.iridium.gradle.resolve

import cc.asylum.iridium.gradle.dependency.ModuleRef
import cc.asylum.iridium.gradle.model.Descriptor
import cc.asylum.iridium.gradle.model.Kind

internal object Resolver {

    fun resolve(
        discovered: List<Descriptor>,
        declared: List<ModuleRef>,
        defaultComponents: List<Descriptor>,
        defaultExtensions: List<Descriptor> = emptyList(),
        disabledSlots: Set<String> = emptySet(),
        disabledExtensions: Set<String> = emptySet(),
    ): Selection {
        val modules = discovered.filter { it.kind == Kind.MODULE }
        val requested = discovered.filter { descriptor ->
            descriptor.kind != Kind.MODULE && declared.any { it.matches(descriptor.coordinates) }
        }
        val requiredSlots = (modules + requested).flatMap { it.requires }.toSet()
        return Selection(
            components = pickComponents(requested, defaultComponents, requiredSlots, disabledSlots),
            extensions = pickExtensions(requested, defaultExtensions, disabledExtensions),
            modules = modules,
        )
    }

    private fun pickComponents(
        requested: List<Descriptor>,
        defaults: List<Descriptor>,
        requiredSlots: Set<String>,
        disabledSlots: Set<String>,
    ): List<Descriptor> {
        val chosen = ArrayList<Descriptor>()
        val claimed = HashSet<String>()
        for (descriptor in requested.filter { it.kind == Kind.COMPONENT }) {
            claim(descriptor, chosen, claimed)
        }

        for (descriptor in defaults.filter { it.kind == Kind.COMPONENT }) {
            val slot = descriptor.slot()
            if (slot != null && (slot in claimed || slot in disabledSlots || slot !in requiredSlots)) {
                continue
            }
            claim(descriptor, chosen, claimed)
        }

        return chosen.distinctBy { it.coordinates.notation() }
    }

    private fun pickExtensions(
        requested: List<Descriptor>,
        defaults: List<Descriptor>,
        disabledExtensions: Set<String>,
    ): List<Descriptor> {
        val chosen = ArrayList<Descriptor>()
        val claimed = HashSet<String>()
        val declaredCoords = HashSet<Pair<String, String>>()

        for (descriptor in requested.filter { it.kind == Kind.EXTENSION }) {
            claim(descriptor, chosen, claimed)
            declaredCoords += descriptor.coordinates.group to descriptor.coordinates.name
        }

        for (descriptor in defaults.filter { it.kind == Kind.EXTENSION }) {
            val key = descriptor.coordinates.group to descriptor.coordinates.name
            val full = "${descriptor.coordinates.group}:${descriptor.coordinates.name}"
            if (key in declaredCoords ||
                descriptor.coordinates.name in disabledExtensions ||
                full in disabledExtensions
            ) {
                continue
            }
            val slot = descriptor.slot()
            if (slot != null && slot in claimed) {
                continue
            }
            claim(descriptor, chosen, claimed)
        }

        return chosen.distinctBy { it.coordinates.notation() }
    }

    private fun claim(
        descriptor: Descriptor,
        chosen: MutableList<Descriptor>,
        claimed: MutableSet<String>,
    ) {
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
