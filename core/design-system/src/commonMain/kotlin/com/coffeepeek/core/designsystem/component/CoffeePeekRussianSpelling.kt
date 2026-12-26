package com.coffeepeek.core.designsystem.component

private val wordToken = Regex("[\\p{L}\\p{M}\\p{N}]+(?:[-'’][\\p{L}\\p{M}\\p{N}]+)*")
private val russianWord = Regex("[а-я]+(?:-[а-я]+)*")

internal fun coffeePeekRussianTypoRanges(text: String, containsWord: (String) -> Boolean): List<IntRange> =
    wordToken.findAll(text).mapNotNull { match ->
        val word = match.value.lowercase().replace('ё', 'е')
        match.range.takeIf { russianWord.matches(word) && !containsWord(word) }
    }.toList()

internal fun ByteArray.containsCoffeePeekRussianWord(word: String): Boolean {
    var lower = 0
    var upper = size
    while (lower < upper) {
        var start = (lower + upper) ushr 1
        while (start > lower && this[start - 1] != '\n'.code.toByte()) start--
        var end = start
        while (end < upper && this[end] != '\n'.code.toByte()) end++
        val entry = decodeToString(start, end)
        when {
            word < entry -> upper = start
            word > entry -> lower = end + 1
            else -> return true
        }
    }
    return false
}
