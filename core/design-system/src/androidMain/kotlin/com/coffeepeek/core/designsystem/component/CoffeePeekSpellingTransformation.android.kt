package com.coffeepeek.core.designsystem.component

import android.text.InputType
import android.view.textservice.SentenceSuggestionsInfo
import android.view.textservice.SpellCheckerSession
import android.view.textservice.SuggestionsInfo
import android.view.textservice.TextInfo
import android.view.textservice.TextServicesManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import androidx.compose.ui.text.input.VisualTransformation
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

// Some IMEs autocorrect when AUTO_CORRECT is absent unless NO_SUGGESTIONS is set.
private val spellingInputInterceptor = PlatformTextInputInterceptor { request, next ->
    next.startInputMethod(PlatformTextInputMethodRequest { editor ->
        val connection = request.createInputConnection(editor)
        editor.inputType = (editor.inputType and InputType.TYPE_TEXT_FLAG_AUTO_CORRECT.inv()) or
            InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        connection
    })
}

@Composable
internal actual fun CoffeePeekSpellingInput(enabled: Boolean, content: @Composable () -> Unit) {
    if (enabled) InterceptPlatformTextInput(spellingInputInterceptor, content) else content()
}

@Composable
internal actual fun rememberCoffeePeekSpellingTransformation(
    value: String,
    enabled: Boolean,
    color: Color,
): VisualTransformation {
    if (!enabled || value.isBlank() || LocalInspectionMode.current) return VisualTransformation.None
    val context = LocalContext.current
    val language = LocalConfiguration.current.locales[0].language
    val manager = remember(context) { context.getSystemService(TextServicesManager::class.java) }
        ?: return VisualTransformation.None
    var typos by remember(manager, value, language) { mutableStateOf(emptyList<IntRange>()) }
    LaunchedEffect(manager, value, language) {
        delay(400.milliseconds)
        if (!manager.isSpellCheckerEnabled) return@LaunchedEffect
        val systemTypos = manager.findCoffeePeekTypos(value)
        typos = if (language == "ru" && systemTypos.isEmpty()) {
            withContext(Dispatchers.IO) { coffeePeekRussianTypos(context.assets, value) }
        } else systemTypos
    }
    return remember(value, typos, color) { CoffeePeekSpellingTransformation(value, typos, color) }
}

private suspend fun TextServicesManager.findCoffeePeekTypos(value: String): List<IntRange> {
    val response = CompletableDeferred<Array<out SentenceSuggestionsInfo?>>()
    val listener = object : SpellCheckerSession.SpellCheckerSessionListener {
        override fun onGetSuggestions(results: Array<out SuggestionsInfo>) = Unit

        override fun onGetSentenceSuggestions(results: Array<out SentenceSuggestionsInfo?>) {
            response.complete(results)
        }
    }
    val session = newSpellCheckerSession(null, null, listener, true) ?: return emptyList()
    return try {
        session.getSentenceSuggestions(arrayOf(TextInfo(value)), 1)
        withTimeoutOrNull(2.seconds) { response.await().filterNotNull().flatMap { it.coffeePeekTypoRanges() } }.orEmpty()
    } finally {
        session.close()
    }
}

private fun SentenceSuggestionsInfo.coffeePeekTypoRanges(): List<IntRange> = buildList {
    for (index in 0 until suggestionsCount) {
        val attributes = getSuggestionsInfoAt(index)?.suggestionsAttributes ?: continue
        if (attributes and SuggestionsInfo.RESULT_ATTR_LOOKS_LIKE_TYPO != 0) {
            val start = getOffsetAt(index)
            add(start until (start + getLengthAt(index)))
        }
    }
}
