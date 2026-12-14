package com.coffeepeek.feature.contributions.impl.change

import com.coffeepeek.feature.contributions.domain.model.*

internal data class ShelfOption(val key: String, val name: String, val grams: Int)

internal data class ShelfEditor(
    val original: ShelfSnapshot = ShelfSnapshot("", emptyList()),
    val query: String = "",
    val results: List<ShelfPack> = emptyList(),
    val changes: Map<String, ShelfPack> = emptyMap(),
    val page: Int = 0,
    val more: Boolean = false,
    val searching: Boolean = false,
    val failed: Boolean = false,
) {
    private val known get() = original.packs.mapTo(mutableSetOf()) { it.key }
    val rows get() = (results + original.packs + changes.values).distinctBy { it.key }
    val selected get() = known.let { current -> (current - changes.keys) + (changes.keys - current) }

    fun toggle(key: String): ShelfEditor {
        val pack = rows.find { it.key == key } ?: return this
        return when {
            key in changes -> copy(changes = changes - key)
            changes.size >= 100 -> this
            else -> copy(changes = changes + (key to pack))
        }
    }

    fun patch(): ShelfPatch {
        val current = known
        return ShelfPatch(original.version, changes.values.map { ShelfDelta(it.slug, it.grams, it.key !in current) })
    }

    fun options(): List<ShelfOption> {
        val current = known
        return rows.map {
            val prefix = if (it.key !in changes) "" else if (it.key in current) "− " else "+ "
            ShelfOption(it.key, "$prefix${it.name} · ${it.roaster}", it.grams)
        }
    }
}
