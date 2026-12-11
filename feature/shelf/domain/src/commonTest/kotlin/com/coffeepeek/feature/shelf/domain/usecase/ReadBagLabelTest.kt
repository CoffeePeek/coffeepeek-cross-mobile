package com.coffeepeek.feature.shelf.domain.usecase

import com.coffeepeek.feature.shelf.domain.model.*
import kotlin.test.*

class ReadBagLabelTest {
    @Test fun russianLabelFindsNameRoasterWeightAndBothTypes() {
        val label = readBagLabel(listOf("RiverRoasters", "ФИЛЬТР", "Колумбия Санта Роса", "кофе в зёрнах", "Масса 200 г"), listOf("River Roasters"))
        assertEquals(BagLabel("Колумбия Санта Роса", "River Roasters", 200, ShelfGrind.Beans, ShelfRoastPurpose.Filter), label)
    }
    @Test fun decimalKilogramsAndGroundEspresso() {
        val label = readBagLabel(listOf("Coffee: Sunrise", "0,25 kg", "GROUND", "ESPRESSO"))
        assertEquals("Sunrise", label.name)
        assertEquals(250, label.weightGrams)
        assertEquals(ShelfGrind.Ground, label.grind)
        assertEquals(ShelfRoastPurpose.Espresso, label.purpose)
    }
    @Test fun ambiguousWeightAndOmniPurposeAreNotGuessed() {
        val label = readBagLabel(listOf("250g / 500g", "Filter & Espresso", "whole beans or ground"))
        assertNull(label.weightGrams)
        assertNull(label.purpose)
        assertNull(label.grind)
    }
    @Test fun datesCaloriesAndRandomMarketingAreNotCoffeeNamesOrWeights() {
        assertTrue(readBagLabel(listOf("12.05.2026", "100 kcal", "COFFEE", "FRESHLY ROASTED")).empty)
    }
    @Test fun roasterUsesLongestFullMatchAndDoesNotMatchShortNoise() {
        assertEquals("River Roasters", readBagLabel(listOf("River Roasters"), listOf("Ri", "River", "River Roasters")).roaster)
    }
}
