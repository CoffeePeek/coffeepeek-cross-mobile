package com.coffeepeek.feature.community.api

data class CommunityStoryPage(val note: String, val photos: List<String>)

/** A story never silently drops a long note or a third photo. Measurement uses the export font. */
fun communityStoryPages(story: CommunityStory, withPhotos: Boolean, photosPerPage: Int = 2,
    measureNoteHeight: (String) -> Double): List<CommunityStoryPage> {
    require(photosPerPage in 1..2)
    val photos = if (withPhotos) story.photos.chunked(photosPerPage) else emptyList()
    val notes = splitStoryNote(story.note, if (photos.isEmpty()) 800.0 else 400.0, measureNoteHeight)
    return List(maxOf(1, notes.size, photos.size)) { index ->
        CommunityStoryPage(notes.getOrElse(index) { "" }, photos.getOrElse(index) { emptyList() })
    }
}

private fun splitStoryNote(note: String, height: Double, measure: (String) -> Double): List<String> {
    if (note.isEmpty()) return emptyList()
    val result = mutableListOf<String>()
    var remaining = note
    while (remaining.isNotEmpty()) {
        val end = fittingStoryPrefix(remaining, height, measure)
        result += remaining.substring(0, end)
        remaining = remaining.substring(end)
    }
    return result
}

private fun fittingStoryPrefix(text: String, height: Double, measure: (String) -> Double): Int {
    if (measure(text) <= height) return text.length
    var low = 1
    var high = text.length
    while (low < high) {
        val middle = (low + high + 1) / 2
        if (measure(text.substring(0, middle)) <= height) low = middle else high = middle - 1
    }
    val boundary = text.lastIndexOfAny(charArrayOf(' ', '\n'), low - 1).takeIf { it >= low / 2 }
    val end = boundary?.plus(1) ?: low
    return safeStoryBoundary(text, end)
}

private fun safeStoryBoundary(text: String, proposed: Int): Int {
    var end = proposed
    val marks = setOf(CharCategory.NON_SPACING_MARK, CharCategory.COMBINING_SPACING_MARK, CharCategory.ENCLOSING_MARK)
    while (end < text.length && (text[end - 1].isHighSurrogate() && text[end].isLowSurrogate() ||
        text[end].category in marks || text[end] == '\u200d' || text[end - 1] == '\u200d')) end++
    return end
}
