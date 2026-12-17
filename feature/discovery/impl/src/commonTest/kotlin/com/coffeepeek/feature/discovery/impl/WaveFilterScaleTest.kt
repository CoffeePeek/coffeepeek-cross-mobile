package com.coffeepeek.feature.discovery.impl

import com.coffeepeek.feature.discovery.impl.search.waveFilterStop
import com.coffeepeek.feature.discovery.impl.search.waveFilterStops
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WaveFilterScaleTest {
    @Test fun allFourWavesRoundTripAndZeroClearsTheFilter() {
        assertNull(waveFilterStops.first())
        assertEquals(listOf(1, 2, 3, 4), waveFilterStops.filterNotNull().map { it.level })
        waveFilterStops.forEachIndexed { index, wave -> assertEquals(index, waveFilterStop(wave)) }
    }
}
