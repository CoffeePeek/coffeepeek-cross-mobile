package com.coffeepeek.feature.profile.impl.ui.compose.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.profile.domain.ProfileSocialLink
import com.coffeepeek.feature.profile.domain.ProfileSocialNetwork
import com.coffeepeek.feature.profile.domain.profileSocialLink
import com.coffeepeek.feature.profile.impl.resources.Res
import com.coffeepeek.feature.profile.impl.resources.*
import org.jetbrains.compose.ui.tooling.preview.Preview

private val AboutIconSize = 22.dp

/**
 * Social networks, city and bio on one tight line. A bio that does not fit moves below as a whole and takes the full width;
 * a missing part leaves no gap or separator.
 */
@Composable
internal fun ProfileAboutLine(city: String?, socialLinks: List<ProfileSocialLink>, about: String?) {
    val place = city?.takeIf(String::isNotBlank)
    val bio = about?.takeIf(String::isNotBlank)
    val hasHead = place != null || socialLinks.isNotEmpty()
    if (!hasHead && bio == null) return
    ProfileAboutLayout(
        head = {
            if (hasHead) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                socialLinks.forEach { ProfileSocialButton(it) }
                if (place != null) ProfilePlace(place)
            }
        },
        separator = { if (hasHead && bio != null) ProfileAboutText(if (place != null) "  •  " else "   ") },
        bio = { if (bio != null) ProfileAboutText(bio) },
    )
}

@Composable
private fun ProfileAboutLayout(head: @Composable () -> Unit, separator: @Composable () -> Unit, bio: @Composable () -> Unit) {
    Layout(listOf(head, separator, bio), Modifier.fillMaxWidth()) { (heads, separators, bios), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val start = heads.firstOrNull()?.measure(loose)
        val dot = separators.firstOrNull()?.measure(loose)
        val text = bios.firstOrNull()
        val taken = (start?.width ?: 0) + (dot?.width ?: 0)
        val fits = text == null || start == null || taken + text.maxIntrinsicWidth(constraints.maxHeight) <= constraints.maxWidth
        val body = text?.measure(if (fits && start != null) loose.copy(maxWidth = constraints.maxWidth - taken) else loose)
        val firstRow = if (fits) maxOf(start?.height ?: 0, body?.height ?: 0) else start?.height ?: 0
        val gap = 6.dp.roundToPx()
        layout(constraints.maxWidth, if (fits) firstRow else firstRow + gap + (body?.height ?: 0)) {
            start?.placeRelative(0, (firstRow - start.height) / 2)
            if (fits) dot?.placeRelative(start?.width ?: 0, (firstRow - dot.height) / 2)
            if (fits) body?.placeRelative(taken, (firstRow - body.height) / 2) else body?.placeRelative(0, firstRow + gap)
        }
    }
}

@Composable
private fun ProfilePlace(name: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        CoffeePeekIcon(CoffeePeekIcons.Location, null, Modifier.size(AboutIconSize), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        ProfileAboutText(name)
    }
}

@Composable
private fun ProfileAboutText(text: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** As small as its icon: Compose widens the touch area to the platform minimum by itself. */
@Composable
private fun ProfileSocialButton(link: ProfileSocialLink) {
    val uriHandler = LocalUriHandler.current
    val label = stringResource(Res.string.profile_open_social, link.network.name, link.username)
    // A device without a browser has nothing to open the address with.
    CoffeePeekIcon(link.network.icon(), label, Modifier.size(AboutIconSize).clip(CircleShape)
        .clickable(role = Role.Button) { runCatching { uriHandler.openUri(link.url) } },
        tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

internal fun ProfileSocialNetwork.icon(): ImageVector = when (this) {
    ProfileSocialNetwork.Instagram -> CoffeePeekIcons.Instagram
    ProfileSocialNetwork.Threads -> CoffeePeekIcons.Threads
    ProfileSocialNetwork.Telegram -> CoffeePeekIcons.Telegram
}

@Composable
private fun ProfileAboutLinePreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    val links = ProfileSocialNetwork.entries.mapNotNull { profileSocialLink(it, "coffeepeek") }
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(Modifier.width(360.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ProfileAboutLine("Minsk", links, "I snap, sip, brew… Okay, kidding, I don’t brew")
            ProfileAboutLine("Minsk", links.take(2), "not a gatekeeper")
            ProfileAboutLine("Minsk", links.take(1), null)
            ProfileAboutLine(null, emptyList(), "I snap, sip, brew")
        }
    }
}

@Preview @Composable private fun ProfileAboutLineLightPreview() = ProfileAboutLinePreview(false)
@Preview @Composable private fun ProfileAboutLineDarkPreview() = ProfileAboutLinePreview(true)
