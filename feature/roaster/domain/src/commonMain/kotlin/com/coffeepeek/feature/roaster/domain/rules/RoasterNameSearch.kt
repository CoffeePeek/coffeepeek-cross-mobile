package com.coffeepeek.feature.roaster.domain.rules

private const val MINIMUM_LETTERS = 3

/** Applied in this order to the Latin letters of both alphabets; the shop search on the server uses the same key. */
private val sounds = listOf(
    "sch" to "6", "sh" to "6", "ch" to "4", "dzh" to "j", "zh" to "j", "kh" to "h", "ph" to "f", "th" to "t", "ts" to "s",
    "ce" to "se", "ci" to "si", "cy" to "si", "c" to "k", "qu" to "kv", "q" to "k", "x" to "ks", "oo" to "u", "ou" to "au",
    "w" to "v", "y" to "i", "z" to "s",
)

private val cyrillic = mapOf(
    'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'ґ' to "g", 'д' to "d", 'е' to "e", 'ё' to "e", 'ж' to "zh",
    'з' to "z", 'и' to "i", 'і' to "i", 'й' to "i", 'к' to "k", 'л' to "l", 'м' to "m", 'н' to "n", 'о' to "o",
    'п' to "p", 'р' to "r", 'с' to "s", 'т' to "t", 'у' to "u", 'ў' to "u", 'ф' to "f", 'х' to "h", 'ц' to "ts",
    'ч' to "ch", 'ш' to "sh", 'щ' to "sh", 'ы' to "i", 'э' to "e", 'ю' to "iu", 'я' to "ia", 'ъ' to "", 'ь' to "",
)

private val accents = buildMap {
    listOf('a' to "áàâäãå", 'e' to "éèêë", 'i' to "íìîï", 'o' to "óòôöõ", 'u' to "úùûü", 'c' to "ç", 'n' to "ñ", 'l' to "ł")
        .forEach { (plain, accented) -> accented.forEach { put(it, plain) } }
}

/**
 * Whether [query] is a part of [name], or sounds like it in the other alphabet: «лавацца» finds "Lavazza", "zerno" finds
 * «Зерно». The spelling has to be close, not equal; words of the same alphabet still have to match as typed.
 */
fun matchesRoasterName(name: String, query: String): Boolean {
    val text = query.trim()
    if (name.contains(text, ignoreCase = true)) return true
    val typed = words(text)
    if (typed.sumOf { word -> word.text.count(Char::isLetter) } < MINIMUM_LETTERS) return false
    val written = words(name)
    return typed.all { word -> written.any { it.answers(word) } }
}

private class SearchWord(val text: String) {
    val isCyrillic = text.any(cyrillic::containsKey)
    val sound = soundOf(text)

    fun answers(query: SearchWord): Boolean =
        if (isCyrillic == query.isCyrillic) text.startsWith(query.text) else soundsLike(query.sound, sound)
}

private fun words(text: String): List<SearchWord> =
    text.lowercase().map { accents[it] ?: it }.joinToString("") { if (it.isLetterOrDigit()) it.toString() else " " }
        .split(' ').filter(String::isNotEmpty).map(::SearchWord)

private fun soundOf(word: String): String {
    val latin = sounds.fold(word.map { cyrillic[it] ?: it.toString() }.joinToString("")) { key, (spelling, sound) ->
        key.replace(spelling, sound)
    }
    // Doubled letters are one sound: "coffee", «лавацца».
    return latin.filterIndexed { index, letter -> index == 0 || latin[index - 1] != letter }
}

private fun soundsLike(query: String, name: String): Boolean {
    if (query.length < MINIMUM_LETTERS) return query == name
    val tolerance = when { query.length < 5 -> 0; query.length < 9 -> 1; else -> 2 }
    return prefixDistance(query, name) <= tolerance
}

/** The fewest edits that turn [query] into any beginning of [name]. */
private fun prefixDistance(query: String, name: String): Int {
    val row = IntArray(name.length + 1) { it }
    query.forEachIndexed { index, letter ->
        var diagonal = row[0]
        row[0] = index + 1
        for (j in 1..name.length) {
            val substitution = diagonal + if (letter == name[j - 1]) 0 else 1
            diagonal = row[j]
            row[j] = minOf(substitution, row[j] + 1, row[j - 1] + 1)
        }
    }
    return row.min()
}
