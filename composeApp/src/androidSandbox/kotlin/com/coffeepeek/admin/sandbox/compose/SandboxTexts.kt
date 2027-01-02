package com.coffeepeek.admin.sandbox.compose

import androidx.annotation.StringRes
import com.coffeepeek.R
import com.coffeepeek.admin.sandbox.SandboxUpdateDelivery
import com.coffeepeek.admin.sandbox.backend.SandboxAuthPolicy
import com.coffeepeek.admin.sandbox.backend.SandboxCities
import com.coffeepeek.admin.sandbox.backend.SandboxContributions
import com.coffeepeek.admin.sandbox.backend.SandboxDiscovery
import com.coffeepeek.admin.sandbox.backend.SandboxFeed
import com.coffeepeek.admin.sandbox.backend.SandboxRating
import com.coffeepeek.admin.sandbox.backend.SandboxScenario
import com.coffeepeek.admin.sandbox.backend.SandboxUpdatePolicy
import com.coffeepeek.admin.theme.ThemeMode

/** A choice in plain words: its name and what will happen after it. */
internal class SandboxText(@param:StringRes val title: Int, @param:StringRes val effect: Int? = null)

internal fun SandboxScenario.text() = when (this) {
    SandboxScenario.Ready -> SandboxText(R.string.sandbox_server_ready, R.string.sandbox_server_ready_effect)
    SandboxScenario.Slow -> SandboxText(R.string.sandbox_server_slow, R.string.sandbox_server_slow_effect)
    SandboxScenario.Offline -> SandboxText(R.string.sandbox_server_offline, R.string.sandbox_server_offline_effect)
    SandboxScenario.ServerError -> SandboxText(R.string.sandbox_server_server_error, R.string.sandbox_server_server_error_effect)
    SandboxScenario.SaveError -> SandboxText(R.string.sandbox_server_save_error, R.string.sandbox_server_save_error_effect)
    SandboxScenario.UploadError -> SandboxText(R.string.sandbox_server_upload_error, R.string.sandbox_server_upload_error_effect)
}

internal fun SandboxDiscovery.text() = when (this) {
    SandboxDiscovery.Seeded -> SandboxText(R.string.sandbox_discovery_seeded, R.string.sandbox_discovery_seeded_effect)
    SandboxDiscovery.Paged -> SandboxText(R.string.sandbox_discovery_paged, R.string.sandbox_discovery_paged_effect)
    SandboxDiscovery.Truncated -> SandboxText(R.string.sandbox_discovery_truncated, R.string.sandbox_discovery_truncated_effect)
    SandboxDiscovery.Empty -> SandboxText(R.string.sandbox_discovery_empty, R.string.sandbox_discovery_empty_effect)
    SandboxDiscovery.SearchFailure -> SandboxText(R.string.sandbox_discovery_search_failure, R.string.sandbox_discovery_search_failure_effect)
    SandboxDiscovery.PageFailure -> SandboxText(R.string.sandbox_discovery_page_failure, R.string.sandbox_discovery_page_failure_effect)
    SandboxDiscovery.RefreshFailure -> SandboxText(R.string.sandbox_discovery_refresh_failure, R.string.sandbox_discovery_refresh_failure_effect)
    SandboxDiscovery.MapFailure -> SandboxText(R.string.sandbox_discovery_map_failure, R.string.sandbox_discovery_map_failure_effect)
    SandboxDiscovery.CatalogFailure -> SandboxText(R.string.sandbox_discovery_catalog_failure, R.string.sandbox_discovery_catalog_failure_effect)
    SandboxDiscovery.CatalogEmpty -> SandboxText(R.string.sandbox_discovery_catalog_empty, R.string.sandbox_discovery_catalog_empty_effect)
    SandboxDiscovery.LongText -> SandboxText(R.string.sandbox_discovery_long_text, R.string.sandbox_discovery_long_text_effect)
}

internal fun SandboxFeed.text() = when (this) {
    SandboxFeed.Single -> SandboxText(R.string.sandbox_feed_single, R.string.sandbox_feed_single_effect)
    SandboxFeed.Paged -> SandboxText(R.string.sandbox_feed_paged, R.string.sandbox_feed_paged_effect)
    SandboxFeed.PageFailsOnce -> SandboxText(R.string.sandbox_feed_page_fails_once, R.string.sandbox_feed_page_fails_once_effect)
    SandboxFeed.InvalidCursor -> SandboxText(R.string.sandbox_feed_invalid_cursor, R.string.sandbox_feed_invalid_cursor_effect)
    SandboxFeed.Empty -> SandboxText(R.string.sandbox_feed_empty, R.string.sandbox_feed_empty_effect)
    SandboxFeed.Failure -> SandboxText(R.string.sandbox_feed_failure, R.string.sandbox_feed_failure_effect)
}

internal fun SandboxContributions.text() = when (this) {
    SandboxContributions.Seeded -> SandboxText(R.string.sandbox_submissions_seeded, R.string.sandbox_submissions_seeded_effect)
    SandboxContributions.Paged -> SandboxText(R.string.sandbox_submissions_paged, R.string.sandbox_submissions_paged_effect)
    SandboxContributions.Empty -> SandboxText(R.string.sandbox_submissions_empty, R.string.sandbox_submissions_empty_effect)
    SandboxContributions.ListFailure -> SandboxText(R.string.sandbox_submissions_list_failure, R.string.sandbox_submissions_list_failure_effect)
    SandboxContributions.SubmitFailure -> SandboxText(R.string.sandbox_submissions_submit_failure, R.string.sandbox_submissions_submit_failure_effect)
}

internal fun SandboxRating.text() = when (this) {
    SandboxRating.Ranked -> SandboxText(R.string.sandbox_rating_ranked, R.string.sandbox_rating_ranked_effect)
    SandboxRating.NewMonth -> SandboxText(R.string.sandbox_rating_new_month, R.string.sandbox_rating_new_month_effect)
}

internal fun SandboxCities.text() = when (this) {
    SandboxCities.Single -> SandboxText(R.string.sandbox_cities_single, R.string.sandbox_cities_single_effect)
    SandboxCities.Several -> SandboxText(R.string.sandbox_cities_several, R.string.sandbox_cities_several_effect)
    SandboxCities.Empty -> SandboxText(R.string.sandbox_cities_empty, R.string.sandbox_cities_empty_effect)
    SandboxCities.Failure -> SandboxText(R.string.sandbox_cities_failure, R.string.sandbox_cities_failure_effect)
}

internal fun SandboxAuthPolicy.text() = when (this) {
    SandboxAuthPolicy.Works -> SandboxText(R.string.sandbox_auth_works, R.string.sandbox_auth_works_effect)
    SandboxAuthPolicy.WrongPassword -> SandboxText(R.string.sandbox_auth_wrong_password, R.string.sandbox_auth_wrong_password_effect)
    SandboxAuthPolicy.EmailTaken -> SandboxText(R.string.sandbox_auth_email_taken, R.string.sandbox_auth_email_taken_effect)
    SandboxAuthPolicy.RegistrationFailure -> SandboxText(R.string.sandbox_auth_registration_failure, R.string.sandbox_auth_registration_failure_effect)
    SandboxAuthPolicy.RecoveryFailure -> SandboxText(R.string.sandbox_auth_recovery_failure, R.string.sandbox_auth_recovery_failure_effect)
    SandboxAuthPolicy.UsernameSelectionRequired -> SandboxText(R.string.sandbox_auth_username_selection_required, R.string.sandbox_auth_username_selection_required_effect)
}

internal fun SandboxUpdatePolicy.text() = when (this) {
    SandboxUpdatePolicy.UpToDate -> SandboxText(R.string.sandbox_version_up_to_date, R.string.sandbox_version_up_to_date_effect)
    SandboxUpdatePolicy.Available -> SandboxText(R.string.sandbox_version_available, R.string.sandbox_version_available_effect)
    SandboxUpdatePolicy.Required -> SandboxText(R.string.sandbox_version_required, R.string.sandbox_version_required_effect)
    SandboxUpdatePolicy.Failure -> SandboxText(R.string.sandbox_version_failure, R.string.sandbox_version_failure_effect)
}

internal fun SandboxUpdateDelivery.text() = when (this) {
    SandboxUpdateDelivery.Succeeds -> SandboxText(R.string.sandbox_delivery_succeeds, R.string.sandbox_delivery_succeeds_effect)
    SandboxUpdateDelivery.DownloadFails -> SandboxText(R.string.sandbox_delivery_download_fails, R.string.sandbox_delivery_download_fails_effect)
    SandboxUpdateDelivery.InstallFails -> SandboxText(R.string.sandbox_delivery_install_fails, R.string.sandbox_delivery_install_fails_effect)
}

internal fun ThemeMode.text() = when (this) {
    ThemeMode.SYSTEM -> SandboxText(R.string.sandbox_theme_system)
    ThemeMode.LIGHT -> SandboxText(R.string.sandbox_theme_light)
    ThemeMode.DARK -> SandboxText(R.string.sandbox_theme_dark)
}
