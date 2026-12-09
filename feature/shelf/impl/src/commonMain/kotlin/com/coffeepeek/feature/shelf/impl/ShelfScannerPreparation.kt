package com.coffeepeek.feature.shelf.impl

import com.coffeepeek.feature.shelf.api.ShelfScannerPreparation
import com.coffeepeek.feature.shelf.domain.repository.BagScanner
import com.coffeepeek.feature.shelf.impl.preparation.ShelfScannerPreparationPolicy

/** Application composition starts [ShelfScannerPreparation.prepare] in its existing root lifecycle scope. */
fun createShelfScannerPreparation(scanner: BagScanner): ShelfScannerPreparation = ShelfScannerPreparationPolicy(scanner)
