package com.coffeepeek.admin.ui.screen.shop

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import coffeepeek.composeapp.generated.resources.Res
import coffeepeek.composeapp.generated.resources.route_choose_app
import coffeepeek.composeapp.generated.resources.route_open_failed
import com.coffeepeek.admin.utils.ErrorHandler
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource

@Composable
internal actual fun ShopRoutePicker(latitude: Double, longitude: Double, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val dismiss = rememberUpdatedState(onDismiss)
    val chooserTitle = stringResource(Res.string.route_choose_app)
    val openFailed = stringResource(Res.string.route_open_failed)
    LaunchedEffect(latitude, longitude, context) {
        val destination = Intent(Intent.ACTION_VIEW, "geo:0,0?q=$latitude,$longitude".toUri())
        val webRoute = Intent(Intent.ACTION_VIEW, buildGoogleMapsRouteUrl(latitude, longitude).toUri())
        val chooser = if (destination.resolveActivity(context.packageManager) != null) {
            // Prefer the providers' directions payloads; other installed maps receive the destination.
            // Android merges matches for the same target component, preferring earlier payloads.
            Intent.createChooser(
                Intent(webRoute).setPackage("com.google.android.apps.maps"),
                chooserTitle,
            ).putExtra(
                Intent.EXTRA_ALTERNATE_INTENTS,
                arrayOf(
                    Intent(Intent.ACTION_VIEW, buildYandexMapsRouteUrl(latitude, longitude).toUri())
                        .setPackage("ru.yandex.yandexmaps"),
                    destination,
                ),
            )
        } else {
            Intent.createChooser(webRoute, chooserTitle)
        }
        try {
            context.startActivity(chooser)
        } catch (_: ActivityNotFoundException) {
            ErrorHandler.showError(openFailed)
        } catch (_: SecurityException) {
            ErrorHandler.showError(openFailed)
        } finally {
            dismiss.value()
        }
    }
}
