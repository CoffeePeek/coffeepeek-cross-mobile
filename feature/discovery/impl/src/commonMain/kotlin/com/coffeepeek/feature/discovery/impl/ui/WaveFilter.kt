package com.coffeepeek.feature.discovery.impl.ui

import androidx.compose.runtime.Composable
import com.coffeepeek.core.designsystem.component.CoffeePeekLabeledSlider
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.discovery.domain.model.CoffeeWave
import com.coffeepeek.feature.discovery.impl.resources.*
import com.coffeepeek.feature.discovery.impl.search.waveFilterStop
import com.coffeepeek.feature.discovery.impl.search.waveFilterStops
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun WaveFilter(selected: CoffeeWave?, onSelect: (CoffeeWave?) -> Unit) {
    val any = stringResource(Res.string.discovery_wave_any)
    val label = selected?.let { stringResource(Res.string.discovery_wave_value, it.level) } ?: any
    CoffeePeekLabeledSlider(stringResource(Res.string.discovery_section_wave), label, waveFilterStop(selected),
        waveFilterStops.map { it?.level?.toString() ?: any }) { onSelect(waveFilterStops[it]) }
}

@Preview @Composable private fun WaveFilterLightPreview() = CoffeePeekTheme(darkTheme = false) { WaveFilter(CoffeeWave.Fourth) {} }
@Preview @Composable private fun WaveFilterDarkPreview() = CoffeePeekTheme(darkTheme = true) { WaveFilter(null) {} }
