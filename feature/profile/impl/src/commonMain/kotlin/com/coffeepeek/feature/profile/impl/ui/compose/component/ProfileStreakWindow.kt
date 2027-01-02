package com.coffeepeek.feature.profile.impl.ui.compose.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekGlassWindow
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.profile.impl.resources.*
import com.coffeepeek.feature.profile.impl.resources.Res
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

/** What the streak card means. Null [weeks] closes it; the last number stays readable while the window leaves. */
@Composable
internal fun ProfileStreakWindow(weeks: Int?, onDismiss: () -> Unit) {
    var shown by remember { mutableIntStateOf(weeks ?: 0) }
    if (weeks != null && weeks != shown) shown = weeks
    CoffeePeekGlassWindow(weeks != null, streakTitle(shown), stringResource(Res.string.profile_close), onDismiss) {
        ProfileStreakContent(shown)
    }
}

@Composable
private fun streakTitle(weeks: Int) =
    stringResource(Res.string.profile_streak_title, weeks, pluralStringResource(Res.plurals.profile_stat_weeks, weeks))

@Composable
private fun ProfileStreakContent(weeks: Int) {
    val colors = MaterialTheme.colorScheme
    val active = weeks > 0
    Box(Modifier.size(76.dp).shadow(8.dp, CircleShape).background(if (active) colors.primary else colors.surface, CircleShape)
        .border(1.dp, if (active) colors.primary else colors.outlineVariant, CircleShape), contentAlignment = Alignment.Center) {
        CoffeePeekIcon(if (active) CoffeePeekIcons.FireFilled else CoffeePeekIcons.Fire, null, Modifier.size(40.dp),
            tint = if (active) colors.onPrimary else colors.onSurface)
    }
    Text(streakTitle(weeks), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
        color = colors.onSurface, textAlign = TextAlign.Center)
    Text(stringResource(Res.string.profile_streak_message), style = MaterialTheme.typography.bodyMedium, color = colors.onSurface,
        textAlign = TextAlign.Center)
}

@Composable
private fun ProfileStreakPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    Surface {
        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ProfileStreakContent(156)
            ProfileStreakContent(0)
        }
    }
}

@Preview @Composable private fun ProfileStreakLightPreview() = ProfileStreakPreview(false)
@Preview @Composable private fun ProfileStreakDarkPreview() = ProfileStreakPreview(true)
