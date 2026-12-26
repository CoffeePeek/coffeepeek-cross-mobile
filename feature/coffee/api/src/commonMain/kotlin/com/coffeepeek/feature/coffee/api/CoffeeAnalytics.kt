package com.coffeepeek.feature.coffee.api

/**
 * Narrow telemetry ports. The application adapts them to its consent-aware analytics; no query text,
 * slugs, names or SDK types cross this boundary. [None] keeps previews and isolated tests silent.
 */
interface CoffeeAnalytics {
    fun detail(): CoffeeDetailAnalytics

    companion object {
        val None: CoffeeAnalytics = object : CoffeeAnalytics {
            override fun detail() = CoffeeDetailAnalytics.None
        }
    }
}

enum class CoffeeDetailSection { Photos, Description, Roaster, SimilarCoffees, Contacts }
enum class CoffeeContentAction { Open, Close, Select, Share }

interface CoffeeDetailAnalytics {
    fun contentInteracted(section: CoffeeDetailSection, action: CoffeeContentAction)
    /** Navigating to the roaster / a similar coffee; lets the destination attribute its entry point. */
    fun roasterOpened()
    fun similarOpened()

    companion object {
        val None: CoffeeDetailAnalytics = object : CoffeeDetailAnalytics {
            override fun contentInteracted(section: CoffeeDetailSection, action: CoffeeContentAction) = Unit
            override fun roasterOpened() = Unit
            override fun similarOpened() = Unit
        }
    }
}

/** Sections whose on-screen exposure the app measures; the feature only marks the container. */
enum class CoffeeExposure { Photos, Roaster, Offers, SimilarCoffees }
