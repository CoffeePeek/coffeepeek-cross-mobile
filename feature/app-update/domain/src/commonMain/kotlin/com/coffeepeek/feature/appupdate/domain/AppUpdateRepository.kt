package com.coffeepeek.feature.appupdate.domain

interface AppUpdateRepository {
    suspend fun fetch(): AppUpdate?

    /** The policy of the last successful [fetch], kept across launches, so a required update still applies offline. */
    suspend fun lastKnown(): AppUpdate?
    suspend fun dismissedVersion(): Long?
    suspend fun dismiss(version: Long)
}
