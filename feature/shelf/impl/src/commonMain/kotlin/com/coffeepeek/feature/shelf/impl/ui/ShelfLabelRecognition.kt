package com.coffeepeek.feature.shelf.impl.ui

import com.coffeepeek.feature.shelf.api.ShelfCoffeeSearch
import com.coffeepeek.feature.shelf.domain.repository.BagScanner
import com.coffeepeek.feature.shelf.domain.usecase.readBagLabel
import com.coffeepeek.feature.shelf.impl.ui.compose.model.*
import kotlinx.coroutines.*

/** One cancellable OCR request per selected image, with stale-photo and user-edit protection. */
internal class ShelfLabelRecognition(
    private val scanner: BagScanner,
    private val coffees: ShelfCoffeeSearch,
    private val scope: CoroutineScope,
    private val state: () -> ShelfAddState,
    private val update: (ShelfAddState.() -> ShelfAddState) -> Unit,
    private val onFilled: () -> Unit = {},
) {
    private var job: Job? = null

    fun read() {
        val photo = state().labelCard ?: return
        job?.cancel()
        val revision = state().formRevision
        val source = state().photo?.bytes ?: photo.bytes
        val frame = state().result?.frame
        update { copy(readingLabel = true, labelFailed = false, label = null) }
        job = scope.launch {
            val text = withTimeoutOrNull(90_000) { scanner.readLabel(source, frame) }
            text?.exceptionOrNull()?.let { if (it is CancellationException) throw it }
            currentCoroutineContext().ensureActive()
            if (state().labelCard !== photo) return@launch
            val names = if (!text?.getOrNull().isNullOrEmpty()) catalogueNames() else emptyList()
            val label = readBagLabel(text?.getOrDefault(emptyList()).orEmpty(), names)
            update { if (labelCard !== photo) this else copy(readingLabel = false, label = label.takeUnless { it.empty },
                labelFailed = text == null || text.isFailure || label.empty) }
            if (state().formRevision == revision && state().labelCard === photo && !label.empty) {
                apply()
                onFilled()
            } else update { if (labelCard === photo) copy(label = null) else this }
        }
    }

    private suspend fun catalogueNames(): List<String> {
        val result = withTimeoutOrNull(10_000) { coffees.roasters("") } ?: return emptyList()
        result.exceptionOrNull()?.let { if (it is CancellationException) throw it }
        return result.getOrDefault(emptyList())
    }

    fun cancel() {
        job?.cancel()
        update { copy(readingLabel = false, label = null, labelFailed = false) }
    }

    fun apply() {
        val label = state().label ?: return
        update { copy(form = form.copy(
            query = form.query.ifBlank { label.name.orEmpty() }, roaster = form.roaster.ifBlank { label.roaster.orEmpty() },
            weightGrams = form.weightGrams ?: label.weightGrams, grind = form.grind ?: label.grind,
            roastPurpose = form.roastPurpose ?: label.purpose,
        ), label = null) }
    }
}

internal val ShelfAddState.labelCard get() = baseResult?.card ?: result?.card
