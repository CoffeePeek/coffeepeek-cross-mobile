package com.coffeepeek.feature.community.api

data class CommunityStoryPage(val note: String, val photos: List<String>, val photoHeight: Int = 544)

/** One readable card: at most two photos, a bounded photo row and a measured note with ellipsis. */
fun communityStoryPage(story: CommunityStory, withPhotos: Boolean, availableHeight: Double,
    measureNoteHeight: (String) -> Double): CommunityStoryPage {
    val height = availableHeight.coerceAtLeast(0.0)
    val noteHeight = if (story.note.isBlank()) 0.0 else measureNoteHeight(story.note)
    val photos = if (withPhotos) story.photos.take(2) else emptyList()
    val photoHeight = fittingStoryPhotoHeight(height, noteHeight).takeIf { photos.isNotEmpty() } ?: 0
    val noteBudget = height - if (photoHeight > 0) photoHeight + 24.0 else 0.0
    val note = ellipsizedStoryNote(story.note, (noteBudget - 28.0).coerceAtLeast(0.0), measureNoteHeight)
    return CommunityStoryPage(note, photos.takeIf { photoHeight > 0 }.orEmpty(), photoHeight)
}

private fun fittingStoryPhotoHeight(height: Double, noteHeight: Double): Int {
    val textSpace = if (noteHeight > 0) 28.0 + minOf(noteHeight, 110.0) else 0.0
    if (height - textSpace - 24.0 < 360.0) return 0
    val fullTextSpace = if (noteHeight > 0) noteHeight + 28.0 else 0.0
    return (height - fullTextSpace - 24.0).coerceIn(360.0, 544.0).toInt()
}

private fun ellipsizedStoryNote(text: String, height: Double, measure: (String) -> Double): String {
    if (text.isBlank()) return ""
    if (measure(text) <= height) return text
    if (measure("…") > height) return ""
    var low = 0
    var high = text.length
    while (low < high) {
        val middle = (low + high + 1) / 2
        val prefix = text.substring(0, safeStoryBoundary(text, middle)).trimEnd()
        if (measure("$prefix…") <= height) low = middle else high = middle - 1
    }
    val boundary = text.lastIndexOfAny(charArrayOf(' ', '\n'), low - 1).takeIf { it >= low * 3 / 4 }
    val end = safeStoryBoundary(text, boundary ?: low)
    return text.substring(0, end).trimEnd() + "…"
}

private fun safeStoryBoundary(text: String, proposed: Int): Int {
    var end = proposed
    while (end in 1 until text.length && unsafeStoryBoundary(text, end)) end--
    return end
}

private fun unsafeStoryBoundary(text: String, end: Int): Boolean {
    val next = text[end]
    val marks = setOf(CharCategory.NON_SPACING_MARK, CharCategory.COMBINING_SPACING_MARK, CharCategory.ENCLOSING_MARK)
    val modifier = next == '\uD83C' && text.getOrNull(end + 1)?.let { it in '\uDFFB'..'\uDFFF' } == true
    return text[end - 1].isHighSurrogate() && next.isLowSurrogate() || next.category in marks ||
        next == '\u200d' || text[end - 1] == '\u200d' || modifier || splitStoryFlag(text, end)
}

private fun splitStoryFlag(text: String, end: Int): Boolean {
    fun regional(index: Int) = text.getOrNull(index) == '\uD83C' &&
        text.getOrNull(index + 1)?.let { it in '\uDDE6'..'\uDDFF' } == true
    if (!regional(end)) return false
    var start = end
    while (start >= 2 && regional(start - 2)) start -= 2
    return (end - start) / 2 % 2 == 1
}
