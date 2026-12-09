package com.coffeepeek.feature.shelf.domain.model

/** Suggestions only: OCR never establishes a catalogue link or overwrites the owner's edits. */
data class BagLabel(
    val name: String? = null,
    val roaster: String? = null,
    val weightGrams: Int? = null,
    val grind: ShelfGrind? = null,
    val purpose: ShelfRoastPurpose? = null,
) {
    val empty: Boolean get() = name == null && roaster == null && weightGrams == null && grind == null && purpose == null
}
