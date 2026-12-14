package com.coffeepeek.feature.shop.domain.model

/** Visible local stock only; weights here have no online price or seller availability. */
data class BranchShelf(val version: String, val coffees: List<BranchCoffee>)
data class BranchCoffee(val slug: String, val name: String, val roaster: String, val grams: List<Int>)
