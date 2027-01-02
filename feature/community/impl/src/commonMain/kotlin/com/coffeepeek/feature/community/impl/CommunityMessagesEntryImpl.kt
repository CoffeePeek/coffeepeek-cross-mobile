package com.coffeepeek.feature.community.impl

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import com.coffeepeek.feature.community.api.CommunityMessagesEntry
import com.coffeepeek.feature.community.impl.ui.messages.MessagesScreen

fun createCommunityMessagesEntry(): CommunityMessagesEntry = object : CommunityMessagesEntry {
    @Composable
    override fun Content(bottomClearance: Dp) = MessagesScreen(bottomClearance)
}
