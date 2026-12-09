package com.coffeepeek.feature.shelf.domain.model

/** Manual and Original are available without downloaded models. */
enum class BagScanMode { Automatic, Manual, Original }

/** Retouching is opt-in. Original always keeps the complete photo without retouching. */
data class BagScanOptions(
    val mode: BagScanMode = BagScanMode.Automatic,
    val frame: BagScanFrame? = null,
    val repair: Boolean = false,
)
