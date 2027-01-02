package com.coffeepeek.admin.sandbox.backend

/** Everything the panel can switch in the fake server. The first value of every enum is the ordinary behaviour. */
internal data class SandboxModes(
    val scenario: SandboxScenario = SandboxScenario.Ready,
    val discovery: SandboxDiscovery = SandboxDiscovery.Seeded,
    val feed: SandboxFeed = SandboxFeed.Single,
    val contributions: SandboxContributions = SandboxContributions.Seeded,
    val cities: SandboxCities = SandboxCities.Single,
    val rating: SandboxRating = SandboxRating.Ranked,
    val authPolicy: SandboxAuthPolicy = SandboxAuthPolicy.Works,
    val updatePolicy: SandboxUpdatePolicy = SandboxUpdatePolicy.UpToDate,
    val populated: Boolean = true,
) {
    /** The app reads the city and filter lists once per process, so another list is visible only after a restart. */
    fun needsRestart(previous: SandboxModes) = cities != previous.cities || filterLists != previous.filterLists

    private val filterLists get() = discovery.takeIf { it == SandboxDiscovery.CatalogFailure || it == SandboxDiscovery.CatalogEmpty }
}

/** Switches the fake server. Data made by the user stays unless [SandboxModes.populated] changes. */
internal fun SandboxBackend.apply(modes: SandboxModes, previous: SandboxModes) {
    if (modes.populated != previous.populated) reset(modes.populated)
    scenario = modes.scenario
    discovery = modes.discovery
    feed = modes.feed
    // Choosing this fixture rebuilds the lists, so an unrelated switch must not touch the submissions.
    if (contributions != modes.contributions) contributions = modes.contributions
    cities = modes.cities
    rating = modes.rating
    authPolicy = modes.authPolicy
    updatePolicy = modes.updatePolicy
}
