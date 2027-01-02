package com.coffeepeek.feature.community.impl.ui.messages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekCard
import com.coffeepeek.core.designsystem.component.CoffeePeekOutlinedButton
import com.coffeepeek.core.designsystem.component.coffeePeekCardBorder
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.community.impl.resources.*
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun MessageFriendsCard(onMessage: () -> Unit) {
    CoffeePeekCard(border = coffeePeekCardBorder(), elevation = 4.dp) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(stringResource(Res.string.community_messages_friends), style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold)
            MessageFriend(stringResource(Res.string.community_messages_friend_anna), "@anna.demo", onMessage)
            MessageFriend(stringResource(Res.string.community_messages_friend_max), "@max.demo", onMessage)
        }
    }
}

@Composable
private fun MessageFriend(name: String, username: String, onMessage: () -> Unit) {
    MessagePersonRow(name, stringResource(Res.string.community_messages_following, username)) {
        CoffeePeekOutlinedButton(onMessage, Modifier.heightIn(min = 48.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp), useGlass = false) {
            Text(stringResource(Res.string.community_messages_message))
        }
    }
}

@Preview @Composable private fun MessageFriendsLightPreview() = CoffeePeekTheme(darkTheme = false) { MessageFriendsCard({}) }
@Preview @Composable private fun MessageFriendsDarkPreview() = CoffeePeekTheme(darkTheme = true) { MessageFriendsCard({}) }
