package com.coffeepeek.core.designsystem.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.ui.tooling.preview.Preview

fun coffeePeekTypography(fontFamily: FontFamily): Typography = with(CoffeePeekTokens.Text) {
    Typography(
        displayLarge = CoffeePeekTextToken(88, 96, 800).style(fontFamily),
        displayMedium = CoffeePeekTextToken(44, 52, 700).style(fontFamily),
        displaySmall = CoffeePeekTextToken(36, 44, 700).style(fontFamily),
        headlineLarge = title1.style(fontFamily),
        headlineMedium = title2.style(fontFamily),
        headlineSmall = title3.style(fontFamily),
        titleLarge = title3.style(fontFamily),
        titleMedium = headline.style(fontFamily),
        titleSmall = callout.style(fontFamily, FontWeight.SemiBold),
        bodyLarge = body.style(fontFamily),
        bodyMedium = callout.style(fontFamily),
        bodySmall = caption.style(fontFamily),
        labelLarge = headline.style(fontFamily),
        labelMedium = callout.style(fontFamily, FontWeight.Medium),
        labelSmall = small.style(fontFamily),
    )
}

private fun CoffeePeekTextToken.style(family: FontFamily, fontWeight: FontWeight = FontWeight(weight)): TextStyle = TextStyle(
    fontFamily = family,
    fontSize = size.sp,
    fontWeight = fontWeight,
    letterSpacing = 0.sp,
    lineHeight = lineHeight.sp,
)

@Composable
private fun CoffeePeekTypographyPreviewContent(darkTheme: Boolean, fontScale: Float = 1f) = CoffeePeekTheme(darkTheme = darkTheme) {
    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
        Surface {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val typography = MaterialTheme.typography
                listOf(typography.headlineLarge, typography.headlineMedium, typography.headlineSmall,
                    typography.titleLarge, typography.titleMedium, typography.titleSmall,
                    typography.bodyLarge, typography.bodyMedium, typography.bodySmall,
                    typography.labelLarge, typography.labelMedium, typography.labelSmall).forEach { style ->
                    Text("Кофе · Кава · Coffee — ${style.fontSize.value}/${style.lineHeight.value}", style = style)
                }
            }
        }
    }
}

@Preview @Composable private fun CoffeePeekTypographyLightPreview() = CoffeePeekTypographyPreviewContent(false)
@Preview @Composable private fun CoffeePeekTypographyDarkPreview() = CoffeePeekTypographyPreviewContent(true)
@Preview @Composable private fun CoffeePeekTypographyLargeLightPreview() = CoffeePeekTypographyPreviewContent(false, 2f)
@Preview @Composable private fun CoffeePeekTypographyLargeDarkPreview() = CoffeePeekTypographyPreviewContent(true, 2f)
