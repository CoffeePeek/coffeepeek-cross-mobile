package com.coffeepeek.feature.homecheckin.impl.ui.data

import com.coffeepeek.feature.homecheckin.impl.ui.compose.previewHomePreparation
import kotlin.test.*

class HomeCheckInDetailDrinkTest {
    @Test fun savedCatalogueDrinkRemainsVisibleInHomeDetails() {
        assertEquals("Фильтр", previewHomePreparation().detailDrinkName())
    }

    @Test fun customDrinkTakesPrecedenceAndBlankCustomFallsBackToSavedDrink() {
        val entry = previewHomePreparation()
        assertEquals("Мой V60", entry.copy(customDrinkName = "Мой V60").detailDrinkName())
        assertEquals("Фильтр", entry.copy(customDrinkName = " ").detailDrinkName())
    }

    @Test fun anAbsentDrinkDoesNotProduceAnEmptyBadge() {
        assertNull(previewHomePreparation().copy(drinkName = " ", customDrinkName = "").detailDrinkName())
    }
}
