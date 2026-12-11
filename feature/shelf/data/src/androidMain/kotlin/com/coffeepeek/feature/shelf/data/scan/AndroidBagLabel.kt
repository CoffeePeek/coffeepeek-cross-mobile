package com.coffeepeek.feature.shelf.data.scan

import android.graphics.Bitmap
import com.coffeepeek.feature.shelf.domain.model.BagScanFrame
import com.googlecode.tesseract.android.TessBaseAPI
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest

/** Own, bounded language downloads; the input and OCR text never leave this device. */
internal class AndroidBagLabel(private val root: () -> File) {
    private val lock = Mutex()
    private val verified = mutableMapOf<String, Long>()

    suspend fun read(photo: ByteArray, frame: BagScanFrame? = null): Result<List<String>> = try {
        lock.withLock { withContext(Dispatchers.IO) { Result.success(recognize(photo, frame)) } }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        Result.failure(IllegalStateException("Label recognition unavailable"))
    } catch (_: LinkageError) {
        Result.failure(IllegalStateException("Label engine unavailable"))
    } catch (_: OutOfMemoryError) {
        Result.failure(IllegalStateException("Label image too large"))
    }

    private suspend fun recognize(photo: ByteArray, frame: BagScanFrame?): List<String> {
        val directory = root()
        for (model in labelModels) prepare(directory, model)
        currentCoroutineContext().ensureActive()
        val image = packLabelImage(AndroidPackImaging, photo, frame)
        val bitmap = Bitmap.createBitmap(image.pixels, image.width, image.height, Bitmap.Config.ARGB_8888)
        return recognizeBitmap(bitmap, directory)
    }

    private suspend fun recognizeBitmap(bitmap: Bitmap, directory: File): List<String> {
        var tess: TessBaseAPI? = null
        try {
            tess = TessBaseAPI()
            check(tess.init(directory.absolutePath, "rus+eng"))
            tess.setPageSegMode(TessBaseAPI.PageSegMode.PSM_SPARSE_TEXT)
            tess.setImage(bitmap)
            val text = tess.utF8Text.orEmpty()
            currentCoroutineContext().ensureActive()
            return text.lineSequence().map(String::trim).filter(String::isNotBlank).take(100).toList()
        } finally {
            tess?.recycle()
            bitmap.recycle()
        }
    }

    private suspend fun prepare(directory: File, model: LabelModel) {
        val target = File(directory, "tessdata/${model.language}.traineddata")
        if (isVerified(target, model)) return
        target.parentFile?.mkdirs()
        val partial = File(target.path + ".part")
        try {
            download(model, partial)
            check(partial.length() == model.size && checksum(partial) == model.sha256)
            check(partial.renameTo(target))
            verified[model.language] = target.lastModified()
        } finally {
            partial.delete()
        }
    }

    private fun isVerified(target: File, model: LabelModel): Boolean {
        if (!target.isFile || target.length() != model.size) return false
        val modified = target.lastModified()
        if (verified[model.language] == modified) return true
        if (checksum(target) != model.sha256) return false
        verified[model.language] = modified
        return true
    }

    private suspend fun download(model: LabelModel, target: File) {
        val url = "https://raw.githubusercontent.com/tesseract-ocr/tessdata_fast/4.1.0/${model.language}.traineddata"
        val connection = URI(url).toURL().openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 20_000
        try {
            check(connection.responseCode == 200)
            connection.inputStream.use { input -> target.outputStream().use { output ->
                val buffer = ByteArray(32 * 1024)
                var total = 0L
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val count = input.read(buffer).takeIf { it > 0 } ?: break
                    total += count
                    check(total <= model.size)
                    output.write(buffer, 0, count)
                }
            } }
        } finally { connection.disconnect() }
    }
}

private data class LabelModel(val language: String, val size: Long, val sha256: String)
private val labelModels = listOf(
    LabelModel("rus", 3861738, "e16e5e036cce1d9ec2b00063cf8b54472625b9e14d893a169e2b0dedeb4df225"),
    LabelModel("eng", 4113088, "7d4322bd2a7749724879683fc3912cb542f19906c83bcc1a52132556427170b2"),
)

private fun checksum(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(32 * 1024)
        while (true) {
            val count = input.read(buffer).takeIf { it > 0 } ?: break
            digest.update(buffer, 0, count)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}
