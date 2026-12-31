package com.coffeepeek.feature.checkinhistory.impl.ui.compose.component

import androidx.compose.foundation.background
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import org.jetbrains.compose.ui.tooling.preview.Preview
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.checkinhistory.domain.model.HistoryCalendarPhoto
import com.coffeepeek.feature.checkinhistory.impl.resources.*
import com.coffeepeek.feature.checkinhistory.impl.ui.data.historyDateTitle
import com.coffeepeek.feature.checkinhistory.impl.ui.data.historyVisitCountLabel
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource

@Composable
internal fun HistoryCalendarDay(day: Int, date: String, total: Long, homeCount: Int,
    isSelected: Boolean, isToday: Boolean, isFuture: Boolean, onSelect: () -> Unit,
    modifier: Modifier = Modifier, photos: List<HistoryCalendarPhoto> = emptyList(), imageContent: HistoryImageContent? = null,
    actionLabel: String? = null) {
    val dateLabel = if (isToday) stringResource(Res.string.history_day_today, historyDateTitle(date)) else historyDateTitle(date)
    val description = stringResource(Res.string.history_day_description, dateLabel, historyVisitCountLabel(total)) +
        if (homeCount > 0) ", " + stringResource(Res.string.history_home_count, homeCount) else ""
    val photo = photos.firstOrNull()
    val shape = RoundedCornerShape(CoffeePeekDimens.radiusMd)
    Box(modifier.aspectRatio(1f).padding(2.dp).clip(shape)
        .background(when {
            isSelected && photo == null -> MaterialTheme.colorScheme.primary
            isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
            isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
            else -> Color.Transparent
        })
        .then(if ((isToday && !isSelected) || (isSelected && photo != null)) {
            Modifier.border(1.dp, MaterialTheme.colorScheme.primary, shape)
        } else Modifier)
        .clickable(enabled = !isFuture, role = Role.Button,
            onClickLabel = actionLabel ?: stringResource(Res.string.history_select_day), onClick = onSelect)
        .semantics(mergeDescendants = true) { contentDescription = description; selected = isSelected },
        contentAlignment = Alignment.Center) {
        if (photo == null) {
            Text(day.toString(), style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isSelected || isToday) FontWeight.SemiBold else FontWeight.Normal,
                color = when {
                    isSelected -> MaterialTheme.colorScheme.onPrimary
                    isFuture -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                    else -> MaterialTheme.colorScheme.onSurface
                }, modifier = Modifier.padding(bottom = if (total > 0) 6.dp else 0.dp)
                    .padding(4.dp).clearAndSetSemantics {})
        } else {
            Box(Modifier.fillMaxSize().padding(start = 4.dp, top = 4.dp, end = 4.dp,
                bottom = if (total > 3) 20.dp else if (total > 0) 14.dp else 4.dp)
                .clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
                val imageModifier = Modifier.aspectRatio(1f, matchHeightConstraintsFirst = true)
                HistoryPhoto(photo.url,
                    if (photo.isCutout) imageModifier else imageModifier.clip(RoundedCornerShape(CoffeePeekDimens.radiusSm)),
                    if (photo.isCutout) ContentScale.Fit else ContentScale.Crop, imageContent)
            }
        }
        HistoryCalendarVisitMarkers(total, isSelected && photo == null,
            Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp))
    }
}

@Composable private fun HistoryCalendarDayPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    HistoryCalendarDay(14, "2026-10-14", 2, 1, isSelected = true, isToday = true, isFuture = false,
        onSelect = {}, modifier = Modifier.width(56.dp))
}
@Preview @Composable private fun HistoryCalendarDayLightPreview() = HistoryCalendarDayPreview(false)
@Preview @Composable private fun HistoryCalendarDayDarkPreview() = HistoryCalendarDayPreview(true)

@Composable private fun HistoryCalendarDayTodayPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    HistoryCalendarDay(14, "2026-10-14", 0, 0, isSelected = false, isToday = true, isFuture = false,
        onSelect = {}, modifier = Modifier.width(56.dp))
}
@Preview @Composable private fun HistoryCalendarDayTodayLightPreview() = HistoryCalendarDayTodayPreview(false)
@Preview @Composable private fun HistoryCalendarDayTodayDarkPreview() = HistoryCalendarDayTodayPreview(true)

@Composable private fun HistoryCalendarDayPhotoPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    HistoryCalendarDay(14, "2026-10-14", 2, 1, isSelected = true, isToday = true, isFuture = false,
        onSelect = {}, modifier = Modifier.width(56.dp),
        photos = listOf(HistoryCalendarPhoto("fixture", true), HistoryCalendarPhoto("fixture-2", false)))
}
@Preview @Composable private fun HistoryCalendarDayPhotoLightPreview() = HistoryCalendarDayPhotoPreview(false)
@Preview @Composable private fun HistoryCalendarDayPhotoDarkPreview() = HistoryCalendarDayPhotoPreview(true)
