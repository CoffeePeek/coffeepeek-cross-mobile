package com.coffeepeek.feature.appupdate.impl.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.coffeepeek.core.designsystem.component.CoffeePeekToast
import com.coffeepeek.core.designsystem.component.CoffeePeekToastTone
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.core.designsystem.theme.reducedMotionDuration
import com.coffeepeek.feature.appupdate.impl.UpdatePhase
import com.coffeepeek.feature.appupdate.impl.UpdateStatus
import com.coffeepeek.feature.appupdate.impl.resources.Res
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_body_downloading_percent
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_check_failed
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_checking
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_download
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_install
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_retry
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_title_available
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_title_downloading
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_title_installing
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_title_ready
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_title_starting
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_title_verifying
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_up_to_date
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

/** Sits under the status bar above the app content; the area around it stays touchable. */
@Composable
internal fun UpdateToast(status: UpdateStatus, onAction: () -> Unit, onClose: () -> Unit) {
    // The message must not change to the next (hidden) state while it slides out.
    var shown by remember { mutableStateOf(status) }
    if (status.toastVisible) SideEffect { shown = status }
    val duration = reducedMotionDuration(220)
    Box(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(horizontal = CoffeePeekDimens.spacing4, vertical = CoffeePeekDimens.spacing2),
        contentAlignment = Alignment.TopCenter,
    ) {
        AnimatedVisibility(
            status.toastVisible,
            enter = slideInVertically(tween(duration)) { -it } + fadeIn(tween(duration)),
            exit = slideOutVertically(tween(duration)) { -it } + fadeOut(tween(duration)),
        ) { UpdateToastContent(if (status.toastVisible) status else shown, onAction, onClose) }
    }
}

@Composable
private fun UpdateToastContent(status: UpdateStatus, onAction: () -> Unit, onClose: () -> Unit) {
    val failed = status.phase.failed
    CoffeePeekToast(
        message = status.message?.takeIf { failed } ?: stringResource(status.phase.title()),
        onClose = onClose,
        detail = status.progress?.let { stringResource(Res.string.appupdate_body_downloading_percent, "${(it * 100).toInt()}%") },
        icon = status.phase.icon(),
        tone = when {
            failed -> CoffeePeekToastTone.Error
            status.phase == UpdatePhase.UpToDate || status.phase == UpdatePhase.Ready -> CoffeePeekToastTone.Success
            else -> CoffeePeekToastTone.Neutral
        },
        progress = status.progress,
        actionLabel = status.phase.action()?.let { stringResource(it) },
        onAction = onAction,
    )
}

private val UpdatePhase.failed: Boolean
    get() = this == UpdatePhase.CheckFailed || this == UpdatePhase.DownloadFailed || this == UpdatePhase.InstallFailed

private fun UpdatePhase.title(): StringResource = when (this) {
    UpdatePhase.Idle, UpdatePhase.Checking -> Res.string.appupdate_checking
    UpdatePhase.UpToDate -> Res.string.appupdate_up_to_date
    UpdatePhase.Available -> Res.string.appupdate_title_available
    UpdatePhase.Starting -> Res.string.appupdate_title_starting
    UpdatePhase.Downloading -> Res.string.appupdate_title_downloading
    UpdatePhase.Verifying -> Res.string.appupdate_title_verifying
    UpdatePhase.Ready -> Res.string.appupdate_title_ready
    UpdatePhase.Installing -> Res.string.appupdate_title_installing
    // The installer always explains its own failures; this text is the check's.
    UpdatePhase.CheckFailed, UpdatePhase.DownloadFailed, UpdatePhase.InstallFailed -> Res.string.appupdate_check_failed
}

private fun UpdatePhase.action(): StringResource? = when (this) {
    UpdatePhase.Available -> Res.string.appupdate_download
    UpdatePhase.Ready -> Res.string.appupdate_install
    UpdatePhase.CheckFailed, UpdatePhase.DownloadFailed, UpdatePhase.InstallFailed -> Res.string.appupdate_retry
    else -> null
}

/** Null while something runs: the toast then shows the loader. */
private fun UpdatePhase.icon(): ImageVector? = when {
    failed -> CoffeePeekIcons.Error
    this == UpdatePhase.Available -> CoffeePeekIcons.Sparkle
    this == UpdatePhase.UpToDate || this == UpdatePhase.Ready -> CoffeePeekIcons.CheckCircle
    else -> null
}

@Composable
private fun UpdateToastPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(Modifier.padding(CoffeePeekDimens.spacing4), verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
            UpdatePhase.entries.drop(1).forEach { phase ->
                UpdateToastContent(UpdateStatus(phase, progress = .4f.takeIf { phase == UpdatePhase.Downloading }), {}, {})
            }
        }
    }
}

@Preview @Composable private fun UpdateToastLightPreview() = UpdateToastPreview(false)
@Preview @Composable private fun UpdateToastDarkPreview() = UpdateToastPreview(true)
