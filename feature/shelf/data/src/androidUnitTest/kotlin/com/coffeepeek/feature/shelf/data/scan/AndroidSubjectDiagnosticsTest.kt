package com.coffeepeek.feature.shelf.data.scan

import kotlin.test.*

class AndroidSubjectDiagnosticsTest {
    @Test fun wrappedFailureDoesNotExposeMessagesFromAnyCause() {
        val native = IllegalArgumentException("private URL or image path")
        val failure = IllegalStateException("account identity", native)
        assertEquals("engine=mlkit stage=inference type=IllegalStateException code=unknown fallback=onnx",
            androidSubjectFailureCode("inference", failure))
    }
}
