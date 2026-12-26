package com.coffeepeek.admin.di.authorblocking

import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.authorblocking.data.createAuthorBlockData
import com.coffeepeek.feature.authorblocking.impl.AuthorBlockingFeature
import com.coffeepeek.feature.authorblocking.impl.createAuthorBlockingFeature
import io.ktor.client.HttpClient

/** Joins the feature's data and presentation for the signed-in account. */
internal fun authorBlockingFeature(client: HttpClient, sessions: SessionReader): AuthorBlockingFeature {
    val account = SessionAuthorBlockingAccount(sessions)
    val data = createAuthorBlockData(client, account)
    return createAuthorBlockingFeature(data.repository, data.visibility, account, data::close)
}
