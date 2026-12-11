package com.coffeepeek.feature.homecheckin.impl.ui.compose

import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import org.jetbrains.compose.ui.tooling.preview.Preview
import com.coffeepeek.core.designsystem.component.CoffeePeekPagerIndicator
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource
import com.coffeepeek.feature.homecheckin.impl.resources.Res
import com.coffeepeek.feature.homecheckin.impl.resources.home_check_in_onboarding_step

@Composable
internal fun GuestCheckInOnboardingIndicator(pager: PagerState) {
    val labels = GuestCheckInOnboardingPage.entries.indices.map {
        coffeePeekStringResource(Res.string.home_check_in_onboarding_step, it + 1, GuestCheckInOnboardingPage.entries.size)
    }
    CoffeePeekPagerIndicator(pager, labels)
}

@Composable
private fun OnboardingIndicatorPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    GuestCheckInOnboardingIndicator(rememberPagerState(initialPage = 2) { GuestCheckInOnboardingPage.entries.size })
}

@Preview @Composable private fun OnboardingIndicatorLightPreview() = OnboardingIndicatorPreview(false)
@Preview @Composable private fun OnboardingIndicatorDarkPreview() = OnboardingIndicatorPreview(true)
