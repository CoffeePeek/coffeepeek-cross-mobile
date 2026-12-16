package com.coffeepeek.feature.loyalty.impl.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import com.coffeepeek.feature.loyalty.impl.resources.*
import org.jetbrains.compose.resources.stringResource
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.coffeepeek.core.designsystem.component.CoffeePeekButton
import com.coffeepeek.feature.loyalty.api.loyaltyQrToken
import com.coffeepeek.feature.loyalty.api.checkInQrToken
import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

internal fun loyaltyQrBitmap(token: String): androidx.compose.ui.graphics.ImageBitmap {
    val size = 320
    val matrix = QRCodeWriter().encode(token, BarcodeFormat.QR_CODE, size, size)
    val pixels = IntArray(size * size) { i -> if (matrix[i % size, i / size]) 0xFF000000.toInt() else -1 }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888).asImageBitmap()
}

@Composable
internal fun LoyaltyQrCamera(modifier: Modifier, onScanned: (String) -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current
    val report by rememberUpdatedState(onScanned)
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) permission.launch(Manifest.permission.CAMERA) }
    if (!granted) {
        Text(stringResource(Res.string.loyalty_camera_reason))
        CoffeePeekButton(stringResource(Res.string.loyalty_camera_permission), { permission.launch(Manifest.permission.CAMERA) })
        return
    }
    val previewView = remember(context) { PreviewView(context).also { it.implementationMode = PreviewView.ImplementationMode.COMPATIBLE } }
    var cameraError by remember { mutableStateOf(false) }
    if (cameraError) Text(stringResource(Res.string.loyalty_camera_unavailable))
    else AndroidView(factory = { previewView }, modifier = modifier)
    BindLoyaltyCamera(previewView, lifecycle, { cameraError = true }) { report(it) }
}

@Composable
private fun BindLoyaltyCamera(
    previewView: PreviewView, lifecycle: androidx.lifecycle.LifecycleOwner,
    failed: () -> Unit, onResult: (String) -> Unit,
) {
    val context = LocalContext.current
    val report by rememberUpdatedState(onResult)
    DisposableEffect(context, lifecycle, previewView) {
        val main = ContextCompat.getMainExecutor(context)
        val worker = Executors.newSingleThreadExecutor()
        val accepting = AtomicBoolean(true)
        val future = ProcessCameraProvider.getInstance(context)
        val preview = Preview.Builder().build().apply { setSurfaceProvider(previewView.surfaceProvider) }
        var active = true
        val analyzer = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
        analyzer.setAnalyzer(worker) { frame ->
            val token = try {
                if (accepting.get()) decodeLoyaltyFrame(frame) else null
            } finally { frame.close() }
            if (token != null && accepting.compareAndSet(true, false)) main.execute { if (active) report(token) }
        }
        var bound: ProcessCameraProvider? = null
        future.addListener({
            if (active) try {
                val provider = future.get()
                provider.bindToLifecycle(lifecycle, CameraSelector.DEFAULT_BACK_CAMERA, preview, analyzer)
                bound = provider
            } catch (_: Exception) { failed() }
        }, main)
        onDispose {
            active = false
            accepting.set(false)
            analyzer.clearAnalyzer()
            bound?.unbind(preview, analyzer)
            worker.shutdown()
        }
    }
}

private fun decodeLoyaltyFrame(frame: ImageProxy): String? {
    val plane = frame.planes.firstOrNull() ?: return null
    if (plane.pixelStride != 1 || plane.rowStride < frame.width) return null
    val buffer = plane.buffer
    val padded = ByteArray(plane.rowStride * frame.height)
    buffer.get(padded, 0, minOf(buffer.remaining(), padded.size))
    val source = PlanarYUVLuminanceSource(padded, plane.rowStride, frame.height, 0, 0, frame.width, frame.height, false)
    val reader = QRCodeReader()
    // Camera buffers keep sensor orientation. Finder patterns work through 90° rotations.
    return try {
        val raw = reader.decode(BinaryBitmap(HybridBinarizer(source))).text
        checkInQrToken(raw) ?: loyaltyQrToken(raw)
    }
    catch (_: ReaderException) { null }
}
