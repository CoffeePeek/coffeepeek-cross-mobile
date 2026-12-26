package com.coffeepeek.core.designsystem

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.theme.CoffeePeekColors
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.coffeePeekTypography
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class DesignTokensTest {
    @Test fun visualTokensAndPlatformTargetsStayDistinct() {
        assertEquals(48.dp, CoffeePeekDimens.controlHeight)
        assertTrue(CoffeePeekDimens.minimumTouchTarget >= 44.dp)
        assertTrue(CoffeePeekDimens.buttonHeight >= CoffeePeekDimens.minimumTouchTarget)
        assertTrue(CoffeePeekDimens.inputMinHeight >= CoffeePeekDimens.minimumTouchTarget)
        assertTrue(CoffeePeekDimens.selectMinHeight >= CoffeePeekDimens.minimumTouchTarget)
        assertEquals(CoffeePeekDimens.buttonHeight, CoffeePeekDimens.buttonRadius * 2)
        assertEquals(16.dp, CoffeePeekDimens.radiusLg)
        assertEquals(24.dp, CoffeePeekDimens.cardRadius)
        assertEquals(16.dp, CoffeePeekDimens.cardPadding)
    }

    @Test fun typographyUsesSuppliedFontInsteadOfApplicationResources() {
        val typography = coffeePeekTypography(FontFamily.Monospace)
        assertEquals(FontFamily.Monospace, typography.bodyLarge.fontFamily)
        assertEquals(17.sp, typography.bodyLarge.fontSize)
        assertEquals(24.sp, typography.bodyLarge.lineHeight)
        assertEquals(FontFamily.Monospace, typography.labelLarge.fontFamily)
    }

    @Test fun iconsKeepIntentionalAliases() {
        assertSame(CoffeePeekIcons.Star, CoffeePeekIcons.StarOutline)
        assertSame(CoffeePeekIcons.Location, CoffeePeekIcons.MyLocation)
        assertTrue(CoffeePeekIcons.Close.defaultWidth.value > 0)
    }

    @Test fun paletteKeepsBrandColor() {
        assertEquals(0xFFFACC15.toInt(), CoffeePeekColors.Primary.toArgb())
    }
}
