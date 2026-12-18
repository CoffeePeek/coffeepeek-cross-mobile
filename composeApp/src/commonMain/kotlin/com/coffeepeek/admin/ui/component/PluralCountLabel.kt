package com.coffeepeek.admin.ui.component

/**
 * The forms are prepared by the localized presentation resource adapter: three Slavic forms (one, few, many)
 * for Russian and Belarusian, two forms (one, other) for English.
 */
internal fun pluralCountLabel(count: Int, forms: List<String>): String = "$count ${pluralCountWord(count, forms)}"

internal fun pluralCountWord(count: Int, forms: List<String>): String = when {
    forms.size == 2 -> if (count == 1) forms[0] else forms[1]
    count % 100 in 11..14 -> forms[2]
    count % 10 == 1 -> forms[0]
    count % 10 in 2..4 -> forms[1]
    else -> forms[2]
}
