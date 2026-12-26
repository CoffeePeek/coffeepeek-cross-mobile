package com.coffeepeek.feature.homecheckin.impl.ui.compose

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import org.jetbrains.compose.resources.painterResource

// All onboarding poster assets are 1200x1518. Fixing the ratio prevents layout jumps
// while Compose Resources decodes each JPEG asynchronously on the first frame.
private const val POSTER_ASPECT_RATIO = 1200f / 1518f

@Composable
internal fun GuestCheckInOnboardingSlide(page: GuestCheckInOnboardingPage) {
    Column(
        Modifier.fillMaxSize()
            .padding(horizontal = CoffeePeekDimens.spacing4, vertical = CoffeePeekDimens.spacing2),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GuestCheckInOnboardingPoster(page, Modifier.weight(1f).fillMaxWidth())
        Text(
            coffeePeekStringResource(page.title),
            modifier = Modifier.padding(top = CoffeePeekDimens.spacing3).semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            coffeePeekStringResource(page.description),
            modifier = Modifier.padding(top = CoffeePeekDimens.spacing1, bottom = CoffeePeekDimens.spacing1),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            minLines = 2,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun GuestCheckInOnboardingPoster(page: GuestCheckInOnboardingPage, modifier: Modifier) {
    val poster = painterResource(page.poster)
    val shape = RoundedCornerShape(CoffeePeekDimens.cardRadius)
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val fittedWidth = minOf(maxWidth, maxHeight * POSTER_ASPECT_RATIO)
        val fittedHeight = fittedWidth / POSTER_ASPECT_RATIO
        Box(
            Modifier.size(fittedWidth, fittedHeight)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = poster,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}
