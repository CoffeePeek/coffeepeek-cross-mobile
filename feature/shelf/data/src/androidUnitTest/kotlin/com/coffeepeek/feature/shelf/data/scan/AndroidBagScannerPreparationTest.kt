package com.coffeepeek.feature.shelf.data.scan

import com.coffeepeek.feature.shelf.data.scan.imaging.Quad
import com.coffeepeek.feature.shelf.domain.model.BagScanFrame
import com.coffeepeek.feature.shelf.domain.model.BagScanMode
import com.coffeepeek.feature.shelf.domain.model.BagScanOptions
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.*

class AndroidBagScannerPreparationTest {
    private val directory = Files.createTempDirectory("shelf-preparation").toFile()
    private val base = DownloadGate("base")
    private val repair = DownloadGate("repair")
    private val scanner = AndroidBagScanner(
        { BagScannerModels(directory, base.model, repair.model) }, { error("Local fixture must not query GMS") },
        preferPlatformSegmenter = false, imaging = PreparationImaging,
    )

    @AfterTest fun cleanUp() { directory.deleteRecursively() }

    @Test fun baseAndRepairCanDownloadAtTheSameTime() = runBlocking {
        withTimeout(5_000) {
            val baseJob = async { scanner.prepare(repair = false) }
            base.entered.await()
            val repairJob = async { scanner.prepare(repair = true) }
            repair.entered.await()
            base.release.complete(Unit)
            repair.release.complete(Unit)
            baseJob.await().getOrThrow()
            repairJob.await().getOrThrow()
            assertEquals(1, base.fetches.get())
            assertEquals(1, repair.fetches.get())
        }
    }

    @Test fun foregroundWaiterRechecksReadinessInsteadOfDownloadingTheSameModelAgain() = runBlocking {
        withTimeout(5_000) {
            val background = async { scanner.prepare() }
            base.entered.await()
            val foreground = async(start = CoroutineStart.UNDISPATCHED) { scanner.prepare() }
            base.release.complete(Unit)
            background.await().getOrThrow()
            foreground.await().getOrThrow()
            assertEquals(1, base.fetches.get())
        }
    }

    @Test fun cancellingForegroundWaiterDoesNotCancelTheBackgroundDownload() = runBlocking {
        withTimeout(5_000) {
            val background = async { scanner.prepare() }
            base.entered.await()
            val foreground = async(start = CoroutineStart.UNDISPATCHED) { scanner.prepare() }
            foreground.cancelAndJoin()
            assertTrue(background.isActive)
            base.release.complete(Unit)
            background.await().getOrThrow()
            scanner.prepare().getOrThrow()
            assertEquals(1, base.fetches.get())
        }
    }

    @Test fun originalAndManualScanFinishWhileRepairIsStillDownloading() = runBlocking {
        withTimeout(5_000) {
            val download = async { scanner.prepare(repair = true) }
            repair.entered.await()
            val original = scanner.scan(byteArrayOf(1), options = BagScanOptions(BagScanMode.Original)).getOrThrow()
            val frame = BagScanFrame(listOf(.1f to .1f, .9f to .1f, .9f to .9f, .1f to .9f))
            val manual = scanner.scan(byteArrayOf(1), options = BagScanOptions(BagScanMode.Manual, frame)).getOrThrow()
            assertNotNull(original.card)
            assertNotNull(manual.card)
            assertTrue(download.isActive)
            assertEquals(0, base.fetches.get())
            repair.release.complete(Unit)
            download.await().getOrThrow()
        }
    }
}

private class DownloadGate(name: String) {
    val entered = CompletableDeferred<Unit>()
    val release = CompletableDeferred<Unit>()
    val fetches = AtomicInteger()
    private val bytes = ByteArray(16) { 1 }
    private val hash = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    val model = BagScannerModel(name, bytes.size.toLong(), hash, BagScannerModelSource { _, file, progress ->
        fetches.incrementAndGet()
        entered.complete(Unit)
        release.await()
        file.writeBytes(bytes)
        progress(bytes.size.toLong())
    })
}

private object PreparationImaging : PackImaging {
    override fun decode(photo: ByteArray, maxSide: Int) = PackImage(60, 80, IntArray(4_800) { -1 })
    override fun scaledDown(image: PackImage, maxSide: Int) = image
    override fun rectified(image: PackImage, quad: Quad, width: Int, height: Int) = PackImage(width, height, IntArray(width * height) { -1 })
    override fun jpeg(image: PackImage, quality: Int) = byteArrayOf(0xFF.toByte(), 0xD8.toByte())
}
