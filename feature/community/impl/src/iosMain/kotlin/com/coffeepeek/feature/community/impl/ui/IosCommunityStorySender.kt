package com.coffeepeek.feature.community.impl.ui

import androidx.compose.runtime.Composable

/** iOS uses the native owner and SwiftUI story renderer, not the shared Compose sheet. */
@Composable
internal actual fun rememberCommunityStorySender(): CommunityStorySender? = null
