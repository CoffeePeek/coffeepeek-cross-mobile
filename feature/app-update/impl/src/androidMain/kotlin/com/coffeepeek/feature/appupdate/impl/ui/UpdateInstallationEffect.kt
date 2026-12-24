package com.coffeepeek.feature.appupdate.impl.ui

import com.coffeepeek.feature.appupdate.impl.resources.Res
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_check_failed
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_downloaded_message
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_restart_action
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_retry_action
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_up_to_date
import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.coffeepeek.feature.appupdate.api.AndroidUpdateInstaller
import com.coffeepeek.feature.appupdate.api.AppUpdateEnvironment
import com.coffeepeek.feature.appupdate.domain.InstallationStage
import com.coffeepeek.feature.appupdate.impl.AppUpdateController
import com.coffeepeek.feature.appupdate.impl.PlayUpdateRetryOutcome
import com.coffeepeek.feature.appupdate.impl.UpdateCheckFeedback
import com.coffeepeek.feature.appupdate.impl.retryPlayUpdate
import org.jetbrains.compose.resources.stringResource
import kotlinx.coroutines.launch

/** Presentation of the app's snackbar: [showRetryIcon] puts the retry icon on the action and [onAction] overrides its click. */
typealias UpdateSnackbarHost = @Composable (SnackbarHostState, Boolean, Boolean, (() -> Unit)?) -> Unit

@Composable
internal fun UpdateInstallationEffect(
    installer: AndroidUpdateInstaller,
    controller: AppUpdateController,
    environment: AppUpdateEnvironment,
    snackbarHost: UpdateSnackbarHost,
    extraBottomClearance: Dp,
) {
    UpdateLaunchers(installer, controller)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { installer.refresh() }
    if (environment.channel == "apk") return

    val policy by controller.state.collectAsState()
    val transfer by installer.state.collectAsState()
    var manualNoticeRequest by remember { mutableIntStateOf(0) }
    var retrying by remember { mutableStateOf(false) }
    var retryNotice by remember { mutableStateOf<PlayUpdateRetryOutcome?>(null) }
    var retryOutcome by remember { mutableStateOf<PlayUpdateRetryOutcome?>(null) }
    var hideRetryResult by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(policy.showPrompt) {
        // A manual check can reveal a previously dismissed downloaded update as well.
        if (policy.showPrompt && policy.manual) {
            manualNoticeRequest++
            if (!retrying) {
                hideRetryResult = false
                retryOutcome = null
            }
        }
        controller.takeNativePrompt(transfer)?.let(installer::download)
    }
    LaunchedEffect(transfer.stage) {
        if (transfer.stage == InstallationStage.Ready) {
            hideRetryResult = false
            retryOutcome = null
        }
    }

    val required = (policy.update ?: transfer.update)?.isRequired(environment.versionCode ?: Long.MAX_VALUE) == true
    val snackbar = remember { SnackbarHostState() }
    val readyMessage = stringResource(Res.string.appupdate_downloaded_message)
    val restart = stringResource(Res.string.appupdate_restart_action)
    val retry = stringResource(Res.string.appupdate_retry_action)
    val outcomeMessage = retryOutcome.localizedMessage()
    val retryNoticeMessage = retryNotice.localizedMessage()
    LaunchedEffect(transfer.stage, transfer.error, required, manualNoticeRequest, retrying, retryOutcome, hideRetryResult,
        outcomeMessage, retryNoticeMessage, readyMessage, restart, retry) {
        if (required && transfer.stage == InstallationStage.Ready && transfer.error == null) {
            installer.install()
        } else if (!required && !hideRetryResult) {
            val ready = transfer.stage == InstallationStage.Ready
            val error = transfer.error.takeUnless { controller.startedSilently && !ready }
            val message = if (retrying) retryNoticeMessage ?: return@LaunchedEffect
                else outcomeMessage ?: error ?: if (ready) readyMessage else return@LaunchedEffect
            val action = when {
                retrying -> retry
                retryOutcome != null -> retry.takeIf { retryOutcome?.canRetry == true }
                ready && transfer.error == null -> restart
                else -> retry
            }
            if (snackbar.showSnackbar(
                    message = message,
                    actionLabel = action,
                    withDismissAction = true,
                    duration = if (retrying) SnackbarDuration.Indefinite else SnackbarDuration.Long,
                ) == SnackbarResult.ActionPerformed
            ) {
                if (ready) installer.install() else controller.check(manual = true)
            } else {
                // Closing or timing out a message is not "Later": the version must be offered again.
                hideRetryResult = true
            }
        }
    }
    Box(
        Modifier.fillMaxSize().padding(
            bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + extraBottomClearance,
        ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        snackbarHost(
            snackbar,
            snackbar.currentSnackbarData?.visuals?.actionLabel == retry,
            retrying,
            if (snackbar.currentSnackbarData?.visuals?.actionLabel == retry) ({
                if (!retrying) {
                    retryNotice = retryOutcome ?: snackbar.currentSnackbarData?.visuals?.message?.let { PlayUpdateRetryOutcome.InstallationError(it) }
                    retryOutcome = null
                    hideRetryResult = false
                    retrying = true
                    scope.launch {
                        try { retryOutcome = retryPlayUpdate(controller, installer) }
                        finally { retrying = false }
                    }
                }
            }) else null,
        )
    }
}

/** Connects the installer to the system screens it needs. Declining Google Play's confirmation is the user's "Later". */
@Composable
private fun UpdateLaunchers(installer: AndroidUpdateInstaller, controller: AppUpdateController) {
    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        installer.consentResult(it.resultCode)
        if (it.resultCode == Activity.RESULT_CANCELED) controller.dismiss()
    }
    val installation = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        installer.installationResult()
    }
    DisposableEffect(installer, consent, installation) {
        installer.requestConsent = {
            controller.nativePromptShown()
            consent.launch(IntentSenderRequest.Builder(it).build())
        }
        installer.requestInstallation = { installation.launch(it) }
        onDispose {
            installer.requestConsent = null
            installer.requestInstallation = null
        }
    }
}

@Composable
private fun PlayUpdateRetryOutcome?.localizedMessage(): String? = when (this) {
    is PlayUpdateRetryOutcome.Check -> stringResource(when (feedback) {
        UpdateCheckFeedback.CheckFailed -> Res.string.appupdate_check_failed
        UpdateCheckFeedback.UpToDate -> Res.string.appupdate_up_to_date
    })
    is PlayUpdateRetryOutcome.InstallationError -> message
    null -> null
}
