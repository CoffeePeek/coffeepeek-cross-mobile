package com.coffeepeek.admin.sandbox

import android.os.Bundle
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.remember
import com.coffeepeek.admin.sandbox.backend.apply
import com.coffeepeek.admin.sandbox.compose.SandboxScreen
import com.coffeepeek.admin.sandbox.compose.SandboxResourceConfiguration
import com.coffeepeek.admin.sandbox.compose.sandboxMotionContext
import com.coffeepeek.admin.ui.component.AndroidHapticFeedback

/** Isolated bootstrap reuses the real graph with local ports, never production services. */
class SandboxActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) openIntent(intent)
        enableEdgeToEdge()
        val fresh = savedInstanceState == null
        setContent(parent = sandboxMotionContext()) {
            val model: SandboxViewModel = viewModel()
            val sandbox = application as SandboxApplication
            remember { if (fresh) launch(sandbox, model) }
            SandboxResourceConfiguration(
                language = intent.getStringExtra("sandbox_locale"),
                fontScale = intent.getFloatExtra("sandbox_font_scale", 0f),
                widthDp = intent.getIntExtra("sandbox_width_dp", 0),
                heightDp = intent.getIntExtra("sandbox_height_dp", 0),
                opaqueGlass = if (intent.hasExtra("sandbox_opaque_glass")) intent.getBooleanExtra("sandbox_opaque_glass", false) else null,
            ) { SandboxScreen(model, sandbox) }
        }
    }

    /** `am start … --es sandbox_feed Paged --es sandbox_place Feed` chooses the modes and the first screen at launch. */
    private fun launch(sandbox: SandboxApplication, model: SandboxViewModel) {
        val modes = SandboxLaunch.modes(intent)
        sandbox.backend.apply(modes, model.state.value.modes)
        model.show(modes)
        val place = SandboxLaunch.place(intent)
        if (place.guest) sandbox.sessions.applySession(null)
        if (place != SandboxPlace.Search) place.open()
    }

    override fun onResume() {
        super.onResume()
        AndroidHapticFeedback.bind(window.decorView)
    }

    override fun onPause() {
        AndroidHapticFeedback.unbind(window.decorView)
        super.onPause()
    }

    private companion object {
        const val EXTRA_LINK = "sandbox_link"
    }

    override fun startActivity(intent: Intent, options: Bundle?) {
        (application as SandboxApplication).blockedExternalAction()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openIntent(intent)
    }

    /** `--es sandbox_link "https://coffeepeek.by/…"` stands in for a link opened by the system camera. */
    private fun openIntent(intent: Intent) {
        com.coffeepeek.admin.notifications.openNotificationIntent(intent)
        intent.getStringExtra(EXTRA_LINK)?.let(com.coffeepeek.admin.di.attribution.AppAttribution::open)
    }
}
