package com.coffeepeek.admin.sandbox

import android.content.ComponentName
import android.content.Intent
import com.coffeepeek.admin.sandbox.backend.SandboxModes

/** The modes and the first screen as launch extras: for `am start` (see SANDBOX.md) and for the restart after another city list. */
internal object SandboxLaunch {
    private const val SCENARIO = "sandbox_scenario"
    private const val DISCOVERY = "sandbox_discovery"
    private const val FEED = "sandbox_feed"
    private const val CONTRIBUTIONS = "sandbox_contributions"
    private const val CITIES = "sandbox_cities"
    private const val RATING = "sandbox_rating"
    private const val AUTH = "sandbox_auth"
    private const val UPDATE = "sandbox_update"
    private const val EMPTY = "sandbox_empty"
    private const val PLACE = "sandbox_place"

    fun modes(intent: Intent) = SandboxModes().let { normal ->
        SandboxModes(
            scenario = intent.choice(SCENARIO, normal.scenario), discovery = intent.choice(DISCOVERY, normal.discovery),
            feed = intent.choice(FEED, normal.feed), contributions = intent.choice(CONTRIBUTIONS, normal.contributions),
            cities = intent.choice(CITIES, normal.cities), rating = intent.choice(RATING, normal.rating), authPolicy = intent.choice(AUTH, normal.authPolicy),
            updatePolicy = intent.choice(UPDATE, normal.updatePolicy), populated = !intent.getBooleanExtra(EMPTY, false),
        )
    }

    fun place(intent: Intent) = intent.choice(PLACE, SandboxPlace.Search)

    fun intent(activity: ComponentName, modes: SandboxModes, place: SandboxPlace): Intent = Intent.makeRestartActivityTask(activity)
        .putExtra(SCENARIO, modes.scenario.name).putExtra(DISCOVERY, modes.discovery.name)
        .putExtra(FEED, modes.feed.name).putExtra(CONTRIBUTIONS, modes.contributions.name)
        .putExtra(CITIES, modes.cities.name).putExtra(RATING, modes.rating.name).putExtra(AUTH, modes.authPolicy.name)
        .putExtra(UPDATE, modes.updatePolicy.name).putExtra(EMPTY, !modes.populated)
        .putExtra(PLACE, place.name)

    private inline fun <reified T : Enum<T>> Intent.choice(name: String, normal: T): T =
        getStringExtra(name)?.let { value -> enumValues<T>().firstOrNull { it.name == value } } ?: normal
}
