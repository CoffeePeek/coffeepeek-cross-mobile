package com.coffeepeek.feature.profile.api

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale

/** Application image port: owns loading, caching and the failure state. */
typealias ProfileImage = @Composable (url: String, description: String?, modifier: Modifier) -> Unit

/** Application full-screen viewer. [originals] parallel [previews]; the viewer upgrades to an original when it differs from its preview. */
typealias ProfilePhotoViewer = @Composable (previews: List<String>, originals: List<String>, initialIndex: Int, onDismiss: () -> Unit) -> Unit

/** Warms image caches for the photos of the visible check-ins: pairs of (check-in id, preview urls). */
typealias ProfilePhotoPrefetch = @Composable (listState: LazyListState, items: List<Pair<String, List<String>>>) -> Unit

class ProfileSlots(
    val image: ProfileImage,
    val photoViewer: ProfilePhotoViewer,
    val photoPrefetch: ProfilePhotoPrefetch,
    /** Fit-scaled logo loading; the regular image port crops covers and avatars. */
    val logoImage: ProfileImage = image,
    val displayDate: @Composable (String) -> String = { it },
    val progressiveImage: @Composable (String, String?, Modifier, ContentScale, (Size) -> Unit) -> Unit =
        { preview, _, modifier, _, _ -> image(preview, null, modifier) },
    val reportCheckIn: (id: String) -> Unit = {},
    /** Only the profile's explicitly featured public collection; empty when hidden. */
    val featuredCollection: @Composable (profileSlug: String) -> Unit = {},
    /** Read-only shelf projection; [ownerView] lets the shelf keep only the owner's own cached preview across route recreation. */
    val shelfPreview: @Composable (profileSlug: String, ownerView: Boolean) -> Unit = { _, _ -> },
    /** The signed-in owner's saved collections, including private lists. */
    val ownerCollection: @Composable () -> Unit = {},
    val onOpenOwnCollections: () -> Unit = {},
    /** Called only while viewing the signed-in owner's counters. */
    val onOwnContributions: (ProfileContribution) -> Unit = {},
    /** Opens only a real catalogue slug supplied by a home check-in's bag. */
    val onOpenCoffee: ((slug: String) -> Unit)? = null,
    val contentReady: @Composable (canonicalPath: String?) -> Unit = {},
    /** Canonical check-in actions; loaded lazily and shared with feed/detail. */
    val checkInMenu: (@Composable (id: String, onChanged: () -> Unit) -> Unit)? = null,
)
