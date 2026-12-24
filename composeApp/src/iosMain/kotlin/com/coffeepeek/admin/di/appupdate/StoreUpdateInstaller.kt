package com.coffeepeek.admin.di.appupdate

import coffeepeek.composeapp.generated.resources.Res
import coffeepeek.composeapp.generated.resources.native_store_open_failed
import com.coffeepeek.feature.appupdate.domain.AppUpdate
import com.coffeepeek.feature.appupdate.domain.InstallationStage
import com.coffeepeek.feature.appupdate.domain.InstallationState
import com.coffeepeek.feature.appupdate.domain.UpdateInstaller
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import platform.Foundation.NSURL
import platform.UIKit.UIApplication

/** Hands the update to the App Store. The app cannot follow it there, only whether the store opened. */
internal class StoreUpdateInstaller(
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
    private val failure: suspend () -> String = { getString(Res.string.native_store_open_failed) },
    private val openPage: (String, (Boolean) -> Unit) -> Unit = ::openStorePage,
) : UpdateInstaller {
    private val mutableState = MutableStateFlow(InstallationState())
    override val state = mutableState.asStateFlow()

    override fun download(update: AppUpdate) {
        if (state.value.busy) return
        mutableState.value = InstallationState(update, InstallationStage.Starting)
        openPage(update.url) { opened ->
            scope.launch {
                mutableState.value = if (opened) InstallationState(update, openedExternally = true)
                    else InstallationState(update, error = failure())
            }
        }
    }

    override fun install() = Unit
    override fun cancel() = Unit
    override fun refresh() = Unit
}

private fun openStorePage(link: String, finished: (Boolean) -> Unit) {
    val url = NSURL.URLWithString(link.trim())
    if (url == null) finished(false)
    else UIApplication.sharedApplication.openURL(url, options = emptyMap<Any?, Any?>()) { opened -> finished(opened) }
}
