package com.coffeepeek.feature.checkinhistory.impl.ui.compose.model

internal sealed interface CheckInHistoryEvent {
    data object Back : CheckInHistoryEvent
    data object SignIn : CheckInHistoryEvent
    data class OpenPhoto(val urls: List<String>, val index: Int, val originalUrls: List<String> = urls) : CheckInHistoryEvent
    data class OpenCheckIn(val id: String) : CheckInHistoryEvent
    data class Create(val source: HistorySource) : CheckInHistoryEvent
    data object CreatePickerOpened : CheckInHistoryEvent
    data object CreatePickerCancelled : CheckInHistoryEvent
}

internal data class CheckInHistoryEventEnvelope(val event: CheckInHistoryEvent, val sessionGeneration: Int) {
    fun isDeliverableTo(generation: Int, isLoggedIn: Boolean): Boolean = sessionGeneration == generation && when (event) {
        CheckInHistoryEvent.Back -> true
        CheckInHistoryEvent.SignIn -> !isLoggedIn
        is CheckInHistoryEvent.OpenPhoto,
        is CheckInHistoryEvent.OpenCheckIn, is CheckInHistoryEvent.Create,
        CheckInHistoryEvent.CreatePickerOpened, CheckInHistoryEvent.CreatePickerCancelled -> isLoggedIn
    }
}
