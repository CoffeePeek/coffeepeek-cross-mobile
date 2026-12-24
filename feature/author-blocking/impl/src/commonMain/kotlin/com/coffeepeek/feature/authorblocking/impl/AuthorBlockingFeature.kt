package com.coffeepeek.feature.authorblocking.impl

import com.coffeepeek.feature.authorblocking.api.AuthorBlockingAccount
import com.coffeepeek.feature.authorblocking.api.AuthorBlockingPresenter
import com.coffeepeek.feature.authorblocking.api.AuthorVisibility
import com.coffeepeek.feature.authorblocking.domain.AuthorBlockRepository

/** Application DI owns the lifecycle; implementation classes remain inside the feature. */
class AuthorBlockingFeature internal constructor(
    val visibility: AuthorVisibility,
    val presenter: AuthorBlockingPresenter,
    private val closeRepository: () -> Unit,
) : AutoCloseable {
    override fun close() {
        presenter.close()
        closeRepository()
    }
}

/** Composition-only factory: the application supplies the data; consumers use the api contracts. */
fun createAuthorBlockingFeature(
    repository: AuthorBlockRepository,
    visibility: AuthorVisibility,
    account: AuthorBlockingAccount,
    closeRepository: () -> Unit,
) = AuthorBlockingFeature(visibility, AuthorBlockingViewModel(repository, account), closeRepository)
