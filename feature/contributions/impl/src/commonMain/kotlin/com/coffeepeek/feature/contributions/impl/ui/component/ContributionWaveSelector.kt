package com.coffeepeek.feature.contributions.impl.ui.component

import androidx.compose.runtime.Composable
import com.coffeepeek.core.designsystem.component.CoffeePeekLabeledSlider
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.contributions.domain.model.ProposedWave
import com.coffeepeek.feature.contributions.impl.resources.*
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun ContributionWaveSelector(selected: ProposedWave?, onSelect: (ProposedWave?) -> Unit) {
    val label = selected?.let { stringResource(Res.string.contributions_wave_value, it.level.toString()) }
        ?: stringResource(Res.string.contributions_wave_unset)
    CoffeePeekLabeledSlider(stringResource(Res.string.contributions_wave_title), label, selected?.level ?: 0,
        listOf("—") + ProposedWave.entries.map { it.level.toString() }) { onSelect(ProposedWave.from(it)) }
}

@Preview @Composable private fun ContributionWaveLightPreview() = CoffeePeekTheme(darkTheme = false) { ContributionWaveSelector(ProposedWave.Second, {}) }
@Preview @Composable private fun ContributionWaveDarkPreview() = CoffeePeekTheme(darkTheme = true) { ContributionWaveSelector(null, {}) }
