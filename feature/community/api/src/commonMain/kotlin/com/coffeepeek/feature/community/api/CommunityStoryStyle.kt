package com.coffeepeek.feature.community.api

/** Carousel order is part of the shared presentation contract. */
enum class CommunityStoryStyle(val dark: Boolean, val patterned: Boolean) {
    Light(false, false),
    LightPattern(false, true),
    Dark(true, false),
    DarkPattern(true, true),
}
