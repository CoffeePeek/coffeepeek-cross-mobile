package com.coffeepeek.feature.discovery.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Values needed by the application's existing viewport/consent exposure guard. */
data class EditorialExposure(
    val placement: String, val citySlug: String?, val collectionSlug: String? = null,
    val revision: String? = null, val position: Int? = null,
)

class EditorialCollectionsHost(
    val exposure: (Modifier, EditorialExposure) -> Modifier = { modifier, _ -> modifier },
    val contentReady: @Composable (String?, Boolean) -> Unit = { _, _ -> },
)
