package com.coffeepeek.feature.shelf.data.scan

import com.coffeepeek.feature.shelf.domain.model.BagScanFailure
import com.coffeepeek.feature.shelf.domain.model.BagScanIssue
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.test.runTest
import platform.Foundation.*
import kotlin.test.*

@OptIn(ExperimentalForeignApi::class)
class IosBagScannerModelsTest {
    private val root = "${NSTemporaryDirectory()}shelf-models-${NSUUID().UUIDString}"
    private val requests = mutableListOf<Pair<String, String?>>()

    @AfterTest fun cleanUp() {
        NSFileManager.defaultManager.removeItemAtPath(root, null)
    }

    @Test fun basePreparationDownloadsOnlyTheSegmenter() = runTest {
        val models = models(mapOf("/u2netp" to "abc", "/migan" to "hello"))
        assertEquals(3, models.missingBytes())
        val progress = mutableListOf<Pair<Long, Long>>()
        models.prepare { done, total -> progress += done to total }
        assertEquals(0, models.missingBytes())
        assertEquals(3L to 3L, progress.last())
        assertEquals(listOf("/u2netp"), requests.map { it.first })
        assertEquals(5, models.missingBytes(repair = true))
    }

    @Test fun repairDoesNotNeedTheSegmenterForAManualCrop() = runTest {
        val models = models(mapOf("/migan" to "hello"))
        models.prepare(true) { _, _ -> }
        assertEquals("$root/migan.onnx", models.model(true))
        assertEquals(3, models.missingBytes())
        assertEquals(0, models.missingBytes(true))
    }

    @Test fun aChecksumMismatchLeavesNoReadyModel() = runTest {
        val models = models(mapOf("/migan" to "jello"))
        val failure = assertFailsWith<BagScanFailure> { models.prepare(true) { _, _ -> } }
        assertEquals(BagScanIssue.ModelDownload, failure.issue)
        assertEquals(5, models.missingBytes(true))
        assertFailsWith<BagScanFailure> { models.model(true) }
        assertFalse(NSFileManager.defaultManager.fileExistsAtPath("$root/migan.onnx.part"))
    }

    @Test fun anInterruptedDownloadResumesWhereItStopped() = runTest {
        write("migan.onnx.part", "he")
        val models = models(mapOf("/migan" to "hello"))
        models.prepare(true) { _, _ -> }
        assertEquals("bytes=2-", requests.single().second)
        assertEquals(0, models.missingBytes(true))
    }

    @Test fun completeVerifiedPartialIsPromotedWithoutNetwork() = runTest {
        write("u2netp.onnx.part", "abc")
        val models = models(emptyMap())
        models.prepare { _, _ -> }
        assertTrue(requests.isEmpty())
        assertEquals(0, models.missingBytes())
    }

    @Test fun sameSizeCorruptionIsDetectedAndReplaced() = runTest {
        val models = models(mapOf("/u2netp" to "abc"))
        models.prepare { _, _ -> }
        write("u2netp.onnx", "xyz")
        assertEquals(3, models.missingBytes())
        assertFailsWith<BagScanFailure> { models.model(false) }
        models.prepare { _, _ -> }
        assertEquals(0, models.missingBytes())
    }

    @Test fun rejectedRangeRetriesFromTheBeginning() = runTest {
        write("migan.onnx.part", "he")
        val models = models(mapOf("/migan" to "hello"), rejectRange = true)
        models.prepare(true) { _, _ -> }
        assertEquals(listOf("bytes=2-", null), requests.map { it.second })
        assertEquals(0, models.missingBytes(true))
    }

    @Test fun anHttpErrorIsADownloadFailure() = runTest {
        val failure = assertFailsWith<BagScanFailure> { models(emptyMap()).prepare { _, _ -> } }
        assertEquals(BagScanIssue.ModelDownload, failure.issue)
    }

    private fun write(name: String, text: String) {
        NSFileManager.defaultManager.createDirectoryAtPath(root, true, null, null)
        NSFileManager.defaultManager.removeItemAtPath("$root/$name", null)
        NSFileManager.defaultManager.createFileAtPath("$root/$name", text.encodeToNSData(), null)
    }

    private fun models(served: Map<String, String>, rejectRange: Boolean = false): IosBagScannerModels {
        val client = HttpClient(MockEngine { request ->
            val path = request.url.encodedPath
            val range = request.headers[HttpHeaders.Range]
            requests += path to range
            val body = served[path] ?: return@MockEngine respond("", HttpStatusCode.NotFound)
            if (range != null && rejectRange) return@MockEngine respond("", HttpStatusCode(416, "Range Not Satisfiable"))
            val from = range?.removePrefix("bytes=")?.removeSuffix("-")?.toInt()
            if (from == null) respond(body) else respond(body.substring(from), HttpStatusCode.PartialContent)
        })
        return IosBagScannerModels(root,
            IosBagScannerModel("u2netp.onnx", 3, ABC_SHA256, "https://models.invalid/u2netp"),
            IosBagScannerModel("migan.onnx", 5, HELLO_SHA256, "https://models.invalid/migan"), client)
    }
}

private const val ABC_SHA256 = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
private const val HELLO_SHA256 = "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824"

@OptIn(ExperimentalForeignApi::class)
private fun String.encodeToNSData(): NSData? = (this as NSString).dataUsingEncoding(NSUTF8StringEncoding)
