package com.coffeepeek.feature.discovery.impl.editorial

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import com.coffeepeek.core.designsystem.component.CoffeePeekCollectionCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.discovery.domain.model.EditorialCollectionSummary
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun EditorialDetailHeader(item: EditorialCollectionSummary, onBack: () -> Unit = {},
    onShare: () -> Unit = {}, shareEnabled: Boolean = true) {
    Column(verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing4)) {
        CoffeePeekCollectionCard(item.title, editorialCollectionSubtitle(item), prominent = true, aspectRatio = 1.5f,
            shape = RoundedCornerShape(bottomStart = CoffeePeekDimens.cardRadius, bottomEnd = CoffeePeekDimens.cardRadius),
            image = { EditorialCover(item.coverUrl, it) },
            overlay = { EditorialDetailTopActions(onBack, onShare, shareEnabled) })
        item.description?.takeIf { it.isNotBlank() }?.let {
            Text(it, Modifier.padding(horizontal = CoffeePeekDimens.spacing4), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun EditorialDetailHeaderPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    Box(Modifier.width(380.dp)) { EditorialDetailHeader(editorialPreviewSummary().copy(description = "Places for a slow morning.")) }
}
@Preview @Composable private fun EditorialHeaderLightPreview() = EditorialDetailHeaderPreview(false)
@Preview @Composable private fun EditorialHeaderDarkPreview() = EditorialDetailHeaderPreview(true)
