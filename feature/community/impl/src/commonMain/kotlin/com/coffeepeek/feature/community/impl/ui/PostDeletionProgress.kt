package com.coffeepeek.feature.community.impl.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekLoader
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.community.impl.resources.*
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun PostDeletionProgress(modifier: Modifier = Modifier) {
    val label = stringResource(Res.string.community_deleting)
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2), verticalAlignment = Alignment.CenterVertically) {
        CoffeePeekLoader(contentDescription = label, size = 20.dp)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PostDeletionProgressPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    PostDeletionProgress()
}

@Preview @Composable private fun PostDeletionProgressLightPreview() = PostDeletionProgressPreview(false)
@Preview @Composable private fun PostDeletionProgressDarkPreview() = PostDeletionProgressPreview(true)
