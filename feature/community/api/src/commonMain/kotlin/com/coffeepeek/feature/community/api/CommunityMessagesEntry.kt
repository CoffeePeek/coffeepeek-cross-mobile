package com.coffeepeek.feature.community.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp

/** The app supplies clearance for its floating tab bar. */
interface CommunityMessagesEntry {
    @Composable
    fun Content(bottomClearance: Dp)
}
