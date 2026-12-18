package com.coffeepeek.core.designsystem.text

import androidx.compose.ui.text.intl.Locale
import kotlin.math.absoluteValue

/**
 * Picks the form for [count] by the rules of the language the resources are shown in: for Russian and
 * Belarusian 1, 21 → [one]; 2–4, 22 → [few]; 0, 5–20, 25 → [many]. Other languages fall back to the English
 * base resources, where 1 → [one] and everything else → [many].
 *
 * `<plurals>` choose a form by the device language's rules, which differ from the app language the user can
 * pick in settings. Keep the three forms as separate strings and choose between them here instead.
 */
fun <T> coffeePeekPluralForm(count: Int, one: T, few: T, many: T): T =
    coffeePeekPluralForm(count, one, few, many, Locale.current.language)

fun <T> coffeePeekPluralForm(count: Int, one: T, few: T, many: T, language: String): T {
    val n = count.absoluteValue
    if (language != "ru" && language != "be") return if (n == 1) one else many
    return when {
        n % 100 in 11..14 -> many
        n % 10 == 1 -> one
        n % 10 in 2..4 -> few
        else -> many
    }
}
