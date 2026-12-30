package com.coffeepeek.feature.community.impl.ui.messages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekButton
import com.coffeepeek.core.designsystem.component.CoffeePeekCard
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.component.CoffeePeekOutlinedButton
import com.coffeepeek.core.designsystem.component.CoffeePeekTextButton
import com.coffeepeek.core.designsystem.component.coffeePeekCardBorder
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.community.impl.resources.*
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun MessageInvitesCard(expanded: Boolean, onExpand: () -> Unit, onInvite: () -> Unit) {
    CoffeePeekCard(border = coffeePeekCardBorder(), elevation = 4.dp) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(stringResource(Res.string.community_messages_invite_title), style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold)
            val names = listOf(Res.string.community_messages_contact_alex, Res.string.community_messages_contact_maria,
                Res.string.community_messages_contact_daniel, Res.string.community_messages_contact_nina,
                Res.string.community_messages_contact_roman)
            names.take(if (expanded) names.size else 3).forEach { resource ->
                MessageInvite(stringResource(resource), onInvite)
            }
            CoffeePeekTextButton(onClick = onExpand, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(if (expanded) Res.string.community_messages_less else Res.string.community_messages_more))
                    CoffeePeekIcon(if (expanded) CoffeePeekIcons.ChevronUp else CoffeePeekIcons.ChevronDown, null, Modifier.size(16.dp))
                }
            }
            CoffeePeekButton(stringResource(Res.string.community_messages_invite_all), onInvite)
        }
    }
}

@Composable
private fun MessageInvite(name: String, onInvite: () -> Unit) {
    MessagePersonRow(name, null) {
        CoffeePeekOutlinedButton(onInvite, Modifier.size(48.dp), contentPadding = PaddingValues(0.dp), useGlass = false) {
            CoffeePeekIcon(CoffeePeekIcons.Send, stringResource(Res.string.community_messages_invite_person, name), Modifier.size(22.dp))
        }
    }
}

@Preview @Composable private fun MessageInvitesLightPreview() = CoffeePeekTheme(darkTheme = false) { MessageInvitesCard(false, {}, {}) }
@Preview @Composable private fun MessageInvitesDarkPreview() = CoffeePeekTheme(darkTheme = true) { MessageInvitesCard(false, {}, {}) }
