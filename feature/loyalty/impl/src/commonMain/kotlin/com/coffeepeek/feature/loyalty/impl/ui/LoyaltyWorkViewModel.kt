package com.coffeepeek.feature.loyalty.impl.ui

import com.coffeepeek.core.presentation.MviViewModel
import com.coffeepeek.feature.loyalty.domain.LoyaltyProblem
import com.coffeepeek.feature.loyalty.domain.LoyaltyWorkRepository
import com.coffeepeek.feature.loyalty.domain.loyaltyFailure
import com.coffeepeek.feature.loyalty.impl.ui.model.LoyaltyWorkAction
import com.coffeepeek.feature.loyalty.impl.ui.model.LoyaltyWorkState
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Cafés where this account works and invitations it can answer. The screen asks for a refresh when shown. */
class LoyaltyWorkViewModel(private val repository: LoyaltyWorkRepository) :
    MviViewModel<LoyaltyWorkState, LoyaltyWorkAction, Nothing>(LoyaltyWorkState()) {
    private val mutex = Mutex()

    override suspend fun handleActionInternal(action: LoyaltyWorkAction) {
        when (action) {
            LoyaltyWorkAction.Refresh -> mutex.withLock { refresh() }
            is LoyaltyWorkAction.Answer -> if (canAnswer(action.invitationId)) {
                updateState { copy(answeringId = action.invitationId, problem = null) }
                mutex.withLock { answer(action.invitationId, action.accept) }
            }
        }
    }

    private fun canAnswer(id: String) = currentState.answeringId == null && currentState.invitations.any { it.id == id }

    /** A failed read keeps what was on screen: a lost connection must not take the QR button away. */
    private suspend fun refresh() {
        repository.invitations().onSuccess { updateState { copy(invitations = it) } }
        repository.shops().onSuccess { updateState { copy(shops = it) } }
    }

    private suspend fun answer(id: String, accept: Boolean) {
        val problem = repository.answer(id, accept).fold({ waiting ->
            updateState { copy(invitations = waiting) }
            if (accept) refresh()
            null
        }, { it.loyaltyFailure().problem })
        if (problem == LoyaltyProblem.InvitationUnavailable) refresh()
        updateState { copy(answeringId = null, problem = problem) }
    }
}
