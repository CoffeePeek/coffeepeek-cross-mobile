package com.coffeepeek.admin.sandbox.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.coffeepeek.R
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import kotlin.math.roundToInt

/** The purple of the Sandbox launcher icon: the one colour the real app never uses. */
private val SandboxPurple = Color(0xFF5C2D91)

private val SandboxDot = Color(0xFFFACC15)

/** A bookmark on the screen edge: always says this is Sandbox, opens its settings and slides away from real buttons. A dot reminds of a special mode. */
@Composable internal fun SandboxMenuButton(changed: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier) {
        val limit = with(LocalDensity.current) { (maxHeight / 2 - 96.dp).coerceAtLeast(0.dp).toPx() }
        var position by remember { mutableFloatStateOf(0f) }
        val drag = rememberDraggableState { position = (position + it).coerceIn(-limit, limit) }
        Column(Modifier.align(Alignment.CenterEnd).offset { IntOffset(0, position.roundToInt()) }
            .draggable(drag, Orientation.Vertical)
            .clickable(onClickLabel = stringResource(if (changed) R.string.sandbox_panel_controls_changed else R.string.sandbox_controls), role = Role.Button, onClick = onClick)
            .padding(start = 8.dp)
            .background(SandboxPurple, RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp))
            .padding(horizontal = 2.dp, vertical = 12.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
            if (changed) Box(Modifier.size(8.dp).background(SandboxDot, CircleShape))
            Text(stringResource(R.string.sandbox_short_banner), Modifier.vertical(), Color.White, style = MaterialTheme.typography.labelSmall)
        }
    }
}

/** Reads from bottom to top and takes the turned size in layout. */
private fun Modifier.vertical() = layout { measurable, _ ->
    val text = measurable.measure(Constraints())
    layout(text.height, text.width) { text.place((text.height - text.width) / 2, (text.width - text.height) / 2) }
}.rotate(-90f)

@PreviewLightDark @Composable private fun SandboxMenuButtonPreview() = CoffeePeekTheme {
    Surface { SandboxMenuButton(changed = true, {}, Modifier.size(320.dp, 480.dp)) }
}
