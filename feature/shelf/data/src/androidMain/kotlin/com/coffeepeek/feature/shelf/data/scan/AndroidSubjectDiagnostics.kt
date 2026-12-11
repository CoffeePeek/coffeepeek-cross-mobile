package com.coffeepeek.feature.shelf.data.scan

import android.util.Log
import com.google.mlkit.common.MlKitException

/** Local diagnostic codes only: never exception messages, stack traces, image bytes, URLs or account data. */
internal fun logAndroidSubjectFailure(stage: String, failure: Exception) {
    Log.w("CoffeePeekScanner", androidSubjectFailureCode(stage, failure))
}

internal fun androidSubjectFailureCode(stage: String, failure: Exception): String {
    val causes = generateSequence<Throwable>(failure) { it.cause }.take(8).toList()
    val mlkit = causes.filterIsInstance<MlKitException>().firstOrNull()
    return "engine=mlkit stage=$stage type=${failure.javaClass.simpleName} code=${mlkit?.errorCode ?: "unknown"} fallback=onnx"
}
