package com.coffeepeek.feature.shelf.data.scan

import com.coffeepeek.feature.shelf.domain.model.BagScanFailure
import com.coffeepeek.feature.shelf.domain.model.BagScanIssue
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import kotlin.test.*

class BagScannerModelsTest {
    private val root = Files.createTempDirectory("shelf-models").toFile()
    private val pushed = File(root, "pushed").apply { mkdirs() }
    private val store = File(root, "store")

    @AfterTest fun cleanUp() { root.deleteRecursively() }

    @Test fun basePreparationDoesNotFetchTheOptionalInpainter() = runTest {
        val models = models(push("u2netp.onnx", 10), push("migan.onnx", 20))
        assertEquals(10, models.missingBytes())
        assertEquals(20, models.missingBytes(repair = true))
        assertFailsWith<BagScanFailure> { models.model(false) }
        val progress = mutableListOf<Pair<Long, Long>>()
        models.prepare { done, total -> progress += done to total }
        assertEquals(0, models.missingBytes())
        assertEquals(10L to 10L, progress.last())
        assertFalse(File(store, "migan.onnx").exists())
        assertFailsWith<BagScanFailure> { models.model(true) }
    }

    @Test fun repairCanBePreparedIndependentlyForAManualCrop() = runTest {
        val models = models(push("u2netp.onnx", 10), push("migan.onnx", 20))
        models.prepare(repair = true) { _, _ -> }
        assertEquals(File(store, "migan.onnx"), models.model(true))
        assertEquals(10, models.missingBytes())
        assertEquals(0, models.missingBytes(repair = true))
    }

    @Test fun aChecksumMismatchLeavesTheOptionalModelUnavailable() = runTest {
        val good = push("u2netp.onnx", 10)
        val wrong = BagScannerModel("migan.onnx", 20, "0".repeat(64), BagScannerModelSource.directory { pushed })
        File(pushed, "migan.onnx").writeBytes(ByteArray(20) { 7 })
        val models = models(good, wrong)
        models.prepare { _, _ -> }
        val failure = assertFailsWith<BagScanFailure> { models.prepare(repair = true) { _, _ -> } }
        assertEquals(BagScanIssue.ModelDownload, failure.issue)
        assertEquals(0, models.missingBytes())
        assertEquals(20, models.missingBytes(repair = true))
        assertFalse(File(store, "migan.onnx.part").exists())
    }

    @Test fun aMissingSourceIsReportedAsAMissingModel() = runTest {
        val absent = BagScannerModel("migan.onnx", 20, "0".repeat(64), BagScannerModelSource.directory { pushed })
        val failure = assertFailsWith<BagScanFailure> { models(push("u2netp.onnx", 10), absent).prepare(true) { _, _ -> } }
        assertEquals(BagScanIssue.ModelMissing, failure.issue)
    }

    @Test fun aCompleteVerifiedPartialIsPromotedWithoutARequest() = runTest {
        val base = push("u2netp.onnx", 10)
        store.mkdirs()
        File(pushed, base.fileName).copyTo(File(store, "${base.fileName}.part"))
        val offline = BagScannerModel(base.fileName, base.sizeBytes, base.sha256, BagScannerModelSource { _, _, _ -> error("Network") })
        val models = models(offline, push("migan.onnx", 20))
        models.prepare { _, _ -> }
        assertEquals(0, models.missingBytes())
        assertFalse(File(store, "${base.fileName}.part").exists())
    }

    @Test fun sameSizeCacheCorruptionIsDetectedAndReplaced() = runTest {
        val models = models(push("u2netp.onnx", 10), push("migan.onnx", 20))
        models.prepare { _, _ -> }
        File(store, "u2netp.onnx").writeBytes(ByteArray(10) { 99 })
        assertEquals(10, models.missingBytes())
        assertFailsWith<BagScanFailure> { models.model(false) }
        models.prepare { _, _ -> }
        assertContentEquals(File(pushed, "u2netp.onnx").readBytes(), models.model(false).readBytes())
    }

    @Test fun aRangeRejectedByTheServerRetriesWithoutTheStaleOffset() = runTest {
        val ranges = mutableListOf<String?>()
        val bytes = ByteArray(10) { it.toByte() }
        val client = HttpClient(MockEngine { request ->
            val range = request.headers[HttpHeaders.Range]
            ranges += range
            if (range == null) respond(bytes) else respond("", HttpStatusCode(416, "Range Not Satisfiable"))
        })
        val base = BagScannerModel("u2netp.onnx", 10, hash(bytes), BagScannerModelSource.https("https://models.invalid/u2netp", client))
        store.mkdirs()
        File(store, "u2netp.onnx.part").writeBytes(byteArrayOf(1, 2))
        val models = models(base, push("migan.onnx", 20))
        models.prepare { _, _ -> }
        assertEquals(listOf("bytes=2-", null), ranges)
        assertEquals(0, models.missingBytes())
        client.close()
    }

    private fun models(segmenter: BagScannerModel, inpainter: BagScannerModel) = BagScannerModels(store, segmenter, inpainter)

    private fun push(name: String, size: Int): BagScannerModel {
        val bytes = ByteArray(size) { it.toByte() }
        File(pushed, name).writeBytes(bytes)
        return BagScannerModel(name, size.toLong(), hash(bytes), BagScannerModelSource.directory { pushed })
    }

    private fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
