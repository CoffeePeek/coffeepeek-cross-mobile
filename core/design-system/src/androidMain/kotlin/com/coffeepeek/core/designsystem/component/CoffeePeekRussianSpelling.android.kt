package com.coffeepeek.core.designsystem.component

import android.content.res.AssetManager
import android.util.LruCache
import java.io.IOException

private val dictionaryBuckets = object : LruCache<Char, ByteArray>(8 * 1024 * 1024) {
    override fun sizeOf(key: Char, value: ByteArray): Int = value.size
}

internal fun coffeePeekRussianTypos(assets: AssetManager, text: String): List<IntRange> =
    coffeePeekRussianTypoRanges(text) { word ->
        assets.coffeePeekRussianBucket(word.first())?.containsCoffeePeekRussianWord(word) ?: true
    }

private fun AssetManager.coffeePeekRussianBucket(initial: Char): ByteArray? {
    dictionaryBuckets[initial]?.let { return it }
    return try {
        // Android packaging unwraps gzip assets and removes the .gz suffix.
        open("coffeepeek/spelling/ru/${initial.code}.txt").use { it.readBytes() }
            .also { dictionaryBuckets.put(initial, it) }
    } catch (_: IOException) {
        null
    }
}
