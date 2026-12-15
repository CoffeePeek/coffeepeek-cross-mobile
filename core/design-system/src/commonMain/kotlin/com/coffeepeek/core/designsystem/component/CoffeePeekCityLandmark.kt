package com.coffeepeek.core.designsystem.component

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import com.coffeepeek.core.designsystem.resources.*
import org.jetbrains.compose.resources.painterResource

/** Shared Compose landmark badge; null represents the existing all-cities option. */
@Composable
fun CoffeePeekCityLandmark(slug: String?) {
    val landmark = when (slug?.trim()?.lowercase()) {
        "minsk" -> Res.drawable.city_landmark_minsk
        "grodno", "grodna", "hrodna" -> Res.drawable.city_landmark_grodno
        "brest", "brest-by" -> Res.drawable.city_landmark_brest
        "gomel", "homel" -> Res.drawable.city_landmark_gomel
        "vitebsk", "vitsebsk" -> Res.drawable.city_landmark_vitebsk
        "mogilev", "mogilyov", "magilyou", "mahilioŭ", "mahiliou" -> Res.drawable.city_landmark_mogilev
        "lida" -> Res.drawable.city_landmark_lida
        "slutsk", "sluck" -> Res.drawable.city_landmark_slutsk
        "moscow", "moskva" -> Res.drawable.city_landmark_moscow
        "", "all", "belarus", null -> Res.drawable.city_landmark_all
        else -> Res.drawable.city_landmark_fallback
    }
    val colors = MaterialTheme.colorScheme
    CoffeePeekIconBadge(
        painter = painterResource(landmark),
        colors = CoffeePeekIconBadgeColors(colors.surfaceVariant, colors.onSurface),
    )
}
