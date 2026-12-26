package com.coffeepeek.feature.roaster.impl.ui.compose.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.roaster.domain.model.RoasterContact
import com.coffeepeek.feature.roaster.impl.resources.Res
import com.coffeepeek.feature.roaster.impl.resources.roaster_contact_open
import com.coffeepeek.feature.roaster.impl.resources.roaster_links_title
import com.coffeepeek.feature.roaster.impl.ui.data.instagramDisplayText
import com.coffeepeek.feature.roaster.impl.ui.data.prettyExternalLink
import org.jetbrains.compose.ui.tooling.preview.Preview

private data class RoasterContactRowItem(val icon: ImageVector, val label: String, val onClick: () -> Unit)

@Composable
internal fun RoasterContactSection(
    contact: RoasterContact?,
    onOpenInstagram: () -> Unit,
    onOpenWebsite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val links = listOfNotNull(
        contact?.instagramLink?.takeIf(String::isNotBlank)?.let {
            RoasterContactRowItem(CoffeePeekIcons.Instagram, instagramDisplayText(it), onOpenInstagram)
        },
        contact?.siteLink?.takeIf(String::isNotBlank)?.let {
            RoasterContactRowItem(CoffeePeekIcons.Globe, prettyExternalLink(it), onOpenWebsite)
        },
    )
    if (links.isEmpty()) return
    RoasterSection(stringResource(Res.string.roaster_links_title), modifier.fillMaxWidth()) {
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(CoffeePeekDimens.cardRadius),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
            links.forEachIndexed { index, item ->
                if (index > 0) HorizontalDivider(Modifier.padding(horizontal = CoffeePeekDimens.spacing4),
                    color = MaterialTheme.colorScheme.outline)
                RoasterContactRow(item)
            }
        }
    }
}

@Composable
private fun RoasterContactRow(item: RoasterContactRowItem, modifier: Modifier = Modifier) {
    val openLabel = stringResource(Res.string.roaster_contact_open, item.label)
    Row(
        modifier.fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = openLabel, onClick = item.onClick)
            .heightIn(min = 56.dp)
            .padding(start = CoffeePeekDimens.spacing4, end = CoffeePeekDimens.spacing1,
                top = CoffeePeekDimens.spacing1, bottom = CoffeePeekDimens.spacing1),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing4),
    ) {
        CoffeePeekIcon(item.icon, null, Modifier.size(24.dp))
        Text(item.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            CoffeePeekIcon(CoffeePeekIcons.ChevronRight, null, Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Preview @Composable private fun RoasterContactSectionLightPreview() = CoffeePeekTheme(darkTheme = false) {
    RoasterContactSection(RoasterContact("@sandbox.roaster", "sandbox.example/roaster"), {}, {})
}

@Preview @Composable private fun RoasterContactSectionDarkPreview() = CoffeePeekTheme(darkTheme = true) {
    RoasterContactSection(RoasterContact("@sandbox.roaster", "sandbox.example/roaster"), {}, {})
}
