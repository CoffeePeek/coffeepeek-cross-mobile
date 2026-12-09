package com.coffeepeek.feature.shelf.data.scan

import android.content.Context
import com.coffeepeek.feature.shelf.domain.model.BagScanFailure
import com.coffeepeek.feature.shelf.domain.model.BagScanIssue
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

/** One model file and where a missing copy comes from. [sha256] is lowercase hex. */
class BagScannerModel(val fileName: String, val sizeBytes: Long, val sha256: String, val source: BagScannerModelSource)

/** Writes the bytes of model [fileName] to [target], continuing a partial [target] when it can. */
fun interface BagScannerModelSource {
    suspend fun fetch(fileName: String, target: File, onBytes: (Long) -> Unit)

    companion object {
        /** Bundled in the APK's assets. */
        fun asset(context: () -> Context, path: String) = BagScannerModelSource { _, target, onBytes ->
            target.delete()
            context().assets.open(path).use { it.copyTo(target, append = false, onBytes) }
        }

        /** Downloaded once over HTTPS (follows redirects like Hugging Face → CDN); resumes with Range when interrupted. */
        fun https(url: String, client: HttpClient) = BagScannerModelSource { _, target, onBytes ->
            client.download(url, target, onBytes)
        }

        /** Copied from a directory, e.g. a file pushed with adb into the Sandbox, which has no network. */
        fun directory(directory: () -> File?) = BagScannerModelSource { fileName, target, onBytes ->
            val source = directory()?.let { File(it, fileName) }?.takeIf(File::isFile) ?: throw BagScanFailure(BagScanIssue.ModelMissing)
            target.delete()
            source.inputStream().use { it.copyTo(target, append = false, onBytes) }
        }
    }
}

/** Plain HTTP client for scanner models only — not the authenticated API client. */
fun createBagScannerDownloadClient(engine: HttpClientEngine): HttpClient = HttpClient(engine) {
    expectSuccess = false
}

/** Each capability verifies only its own pinned model, including an existing cache of the same size. */
internal class BagScannerModels(private val directory: File, private val segmenter: BagScannerModel, private val inpainter: BagScannerModel) {
    fun missingBytes(repair: Boolean = false): Long = selected(repair).let { if (isReady(it)) 0 else it.sizeBytes }

    fun model(repair: Boolean): File = selected(repair).let {
        file(it).takeIf { _ -> isReady(it) } ?: throw BagScanFailure(BagScanIssue.ModelMissing)
    }

    suspend fun prepare(repair: Boolean = false, onProgress: (Long, Long) -> Unit) {
        val model = selected(repair)
        if (isReady(model)) return
        val partial = File(directory.apply { mkdirs() }, "${model.fileName}.part")
        if (!matches(partial, model)) fetch(model, partial, onProgress)
        currentCoroutineContext().ensureActive()
        file(model).delete()
        check(partial.renameTo(file(model)))
        onProgress(model.sizeBytes, model.sizeBytes)
    }

    private suspend fun fetch(model: BagScannerModel, partial: File, progress: (Long, Long) -> Unit) {
        if (partial.length() >= model.sizeBytes) partial.delete()
        model.source.fetch(model.fileName, partial) { progress(it, model.sizeBytes) }
        currentCoroutineContext().ensureActive()
        if (!matches(partial, model)) {
            partial.delete()
            throw BagScanFailure(BagScanIssue.ModelDownload)
        }
    }

    private fun selected(repair: Boolean) = if (repair) inpainter else segmenter
    private fun file(model: BagScannerModel) = File(directory, model.fileName)
    private fun isReady(model: BagScannerModel) = matches(file(model), model)
    private fun matches(file: File, model: BagScannerModel) =
        file.isFile && file.length() == model.sizeBytes && file.sha256() == model.sha256
}

private suspend fun HttpClient.download(url: String, target: File, onBytes: (Long) -> Unit) {
    try {
        if (!downloadAttempt(url, target, onBytes)) {
            target.delete()
            if (!downloadAttempt(url, target, onBytes)) throw BagScanFailure(BagScanIssue.ModelDownload)
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: BagScanFailure) {
        throw failure
    } catch (_: Exception) {
        throw BagScanFailure(BagScanIssue.ModelDownload)
    }
}

/** A stale Range offset gets one clean retry, never a permanent HTTP 416 loop. */
private suspend fun HttpClient.downloadAttempt(url: String, target: File, onBytes: (Long) -> Unit): Boolean {
    val offset = target.length()
    return prepareGet(url) {
        header(HttpHeaders.UserAgent, "CoffeePeek")
        if (offset > 0) header(HttpHeaders.Range, "bytes=$offset-")
    }.execute { response ->
        if (response.status.value == 416 && offset > 0) return@execute false
        val resumed = response.status == HttpStatusCode.PartialContent
        if (!resumed && response.status != HttpStatusCode.OK) throw BagScanFailure(BagScanIssue.ModelDownload)
        response.bodyAsChannel().copyToFile(target, resumed, onBytes)
        true
    }
}

/** Copies with cancellation checks; [onBytes] gets the file's total length so far. */
private suspend fun io.ktor.utils.io.ByteReadChannel.copyToFile(target: File, append: Boolean, onBytes: (Long) -> Unit) {
    var written = if (append) target.length() else 0L
    java.io.FileOutputStream(target, append).use { out ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
            currentCoroutineContext().ensureActive()
            val read = readAvailable(buffer, 0, buffer.size)
            if (read <= 0) break
            out.write(buffer, 0, read)
            written += read
            onBytes(written)
        }
    }
}

private suspend fun InputStream.copyTo(target: File, append: Boolean, onBytes: (Long) -> Unit) {
    var written = if (append) target.length() else 0L
    java.io.FileOutputStream(target, append).use { out ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
            currentCoroutineContext().ensureActive()
            val read = read(buffer)
            if (read < 0) break
            out.write(buffer, 0, read)
            written += read
            onBytes(written)
        }
    }
}

private fun File.sha256(): String {
    val digest = MessageDigest.getInstance("SHA-256")
    inputStream().use { input ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}
