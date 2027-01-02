package com.coffeepeek.feature.profile.impl.ui.compose.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import org.jetbrains.compose.ui.tooling.preview.Preview

/** Soft metal tints around a light disc, the same in both themes, so the number is always dark. */
internal enum class ProfileMedal(rim: Long, vararg tints: Long) {
    Pearl(0xFFC9CDD5, 0xFFF7F8FA, 0xFFC9EFD8, 0xFFFBFBFC, 0xFFD6D0F6, 0xFFF3F4F7, 0xFFFBD3DA, 0xFFFCFCFD, 0xFFC6E2FA, 0xFFF7F8FA),
    Gold(0xFFD9A514, 0xFFFFF3C4, 0xFFFFD84A, 0xFFFFF8DC, 0xFFF5BE2E, 0xFFFFF1B8, 0xFFFFD23F, 0xFFFFF3C4),
    Silver(0xFFAEB4BE, 0xFFFAFBFC, 0xFFD3D8E0, 0xFFFFFFFF, 0xFFBFC6D0, 0xFFF4F6F8, 0xFFCDD3DB, 0xFFFAFBFC),
    Bronze(0xFFB9743F, 0xFFFBE3CF, 0xFFE3A577, 0xFFFDEEE1, 0xFFD48F5C, 0xFFF8DAC2, 0xFFE0A070, 0xFFFBE3CF);

    val rim = Color(rim)
    val tints = tints.map { Color(it) }

    companion object {
        /** The first three places have their own metal; later ones have none. */
        fun ofPlace(rank: Int): ProfileMedal? = when (rank) { 1 -> Gold; 2 -> Silver; 3 -> Bronze; else -> null }
    }
}

private val MedalInk = Color(0xFF1A1412)

@Composable
internal fun ProfileRankMedal(rank: Int, medal: ProfileMedal, modifier: Modifier = Modifier) {
    Box(modifier.defaultMinSize(38.dp, 38.dp).background(Brush.sweepGradient(medal.tints), CircleShape)
        .border(1.dp, medal.rim, CircleShape).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
        Text(rank.toString(), color = MedalInk, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun ProfileRankMedalPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (1..3).forEach { ProfileRankMedal(it, ProfileMedal.ofPlace(it)!!) }
            ProfileRankMedal(1204, ProfileMedal.Pearl)
        }
    }
}

@Preview @Composable private fun ProfileRankMedalLightPreview() = ProfileRankMedalPreview(false)
@Preview @Composable private fun ProfileRankMedalDarkPreview() = ProfileRankMedalPreview(true)
