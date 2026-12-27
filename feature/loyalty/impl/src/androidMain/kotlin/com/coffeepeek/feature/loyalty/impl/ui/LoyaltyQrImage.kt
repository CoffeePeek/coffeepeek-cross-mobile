package com.coffeepeek.feature.loyalty.impl.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekLoader
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

/** Always black on white: cameras read an inverted code badly. Without [url] the square stays empty. */
@Composable
internal fun LoyaltyQrImage(url: String?, description: String, loading: Boolean, modifier: Modifier = Modifier) {
    Box(modifier.widthIn(max = 340.dp).fillMaxWidth().aspectRatio(1f)
        .background(Color.White, RoundedCornerShape(CoffeePeekDimens.cardRadius)).padding(CoffeePeekDimens.spacing5),
        contentAlignment = Alignment.Center) {
        if (url != null) Image(remember(url) { qrBitmap(url) }, description, Modifier.fillMaxWidth().aspectRatio(1f),
            filterQuality = FilterQuality.None)
        else if (loading) CoffeePeekLoader()
    }
}

private fun qrBitmap(url: String): ImageBitmap {
    val matrix = QRCodeWriter().encode(url, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 0))
    val size = matrix.width
    val pixels = IntArray(size * size) { if (matrix[it % size, it / size]) 0xFF000000.toInt() else -1 }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888).asImageBitmap()
}

@PreviewLightDark
@Composable
private fun LoyaltyQrImagePreview() = CoffeePeekTheme {
    LoyaltyQrImage("https://coffeepeek.by/coffee-shops/preview?checkin=1&qr=preview", "QR", loading = false)
}
