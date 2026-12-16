package com.coffeepeek.feature.shop.impl.ui.compose.model

import com.coffeepeek.feature.shop.impl.resources.*
import org.jetbrains.compose.resources.StringResource

internal enum class ShopWave(val level: Int, val numeral: String, val hint: StringResource) {
    First(1, "I", Res.string.shop_wave_first),
    Second(2, "II", Res.string.shop_wave_second),
    Third(3, "III", Res.string.shop_wave_third),
    Fourth(4, "IV", Res.string.shop_wave_fourth);

    companion object {
        fun from(level: Int?) = entries.firstOrNull { it.level == level }
    }
}
