package com.coffeepeek.admin.ui.component

import com.coffeepeek.core.designsystem.icons.CoffeePeekBrewIcons
import org.jetbrains.compose.resources.DrawableResource

/** Keyword match on the method name (RU/EN). Generic coffee icon is the fallback. */
fun brewMethodIcon(name: String): DrawableResource =
    CoffeePeekBrewIcons.forCatalogName(name)
