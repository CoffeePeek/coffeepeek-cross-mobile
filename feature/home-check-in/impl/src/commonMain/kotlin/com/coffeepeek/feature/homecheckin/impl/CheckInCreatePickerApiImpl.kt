package com.coffeepeek.feature.homecheckin.impl

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.coffeepeek.feature.homecheckin.api.CheckInCreateActions
import com.coffeepeek.feature.homecheckin.api.CheckInCreatePickerEntry
import com.coffeepeek.feature.homecheckin.api.CheckInCreateShops
import com.coffeepeek.feature.homecheckin.impl.ui.compose.CheckInCreatePickerContent

fun createCheckInCreatePickerEntry(): CheckInCreatePickerEntry = CheckInCreatePickerApiImpl()

private class CheckInCreatePickerApiImpl : CheckInCreatePickerEntry {
    @Composable
    override fun Content(shops: CheckInCreateShops, actions: CheckInCreateActions, modifier: Modifier) {
        CheckInCreatePickerContent(shops, actions, modifier)
    }
}
