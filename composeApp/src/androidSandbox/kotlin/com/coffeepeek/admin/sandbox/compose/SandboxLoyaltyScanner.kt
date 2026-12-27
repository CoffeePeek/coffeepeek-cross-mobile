package com.coffeepeek.admin.sandbox.compose

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.coffeepeek.R
import com.coffeepeek.admin.sandbox.backend.SandboxLoyaltyBackend
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme

/** Stands in for the camera: Sandbox has no camera permission, so the QR to "scan" is picked from a list. */
@Composable
internal fun SandboxLoyaltyScanner(onRead: (String) -> Unit, onClose: () -> Unit) = Dialog(onClose) {
    Surface(shape = MaterialTheme.shapes.large) { SandboxLoyaltyCodes(onRead, onClose) }
}

@Composable
private fun SandboxLoyaltyCodes(onRead: (String) -> Unit, onClose: () -> Unit) = Column(Modifier.padding(12.dp)) {
    val cafe = SandboxLoyaltyBackend.CAFE
    val codes = listOf(
        R.string.sandbox_loyalty_phone to SandboxLoyaltyBackend.link(cafe, SandboxLoyaltyBackend.PHONE),
        R.string.sandbox_loyalty_printed to SandboxLoyaltyBackend.link(cafe, SandboxLoyaltyBackend.PRINTED),
        R.string.sandbox_loyalty_expired to SandboxLoyaltyBackend.link(cafe, SandboxLoyaltyBackend.EXPIRED),
        R.string.sandbox_loyalty_other to SandboxLoyaltyBackend.link("sandbox-lab", SandboxLoyaltyBackend.PHONE),
        R.string.sandbox_loyalty_foreign to "https://example.invalid/menu",
    )
    codes.forEach { (label, text) -> TextButton({ onRead(text) }) { Text(stringResource(label)) } }
    TextButton(onClose) { Text(stringResource(R.string.sandbox_close)) }
}

@PreviewLightDark
@Composable
private fun SandboxLoyaltyScannerPreview() = CoffeePeekTheme { Surface { SandboxLoyaltyCodes({}, {}) } }
