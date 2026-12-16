package com.coffeepeek.feature.loyalty.domain

/** Server-assigned point binding. Regranting at the same revision is not the same grant. */
data class PointBinding(
    val businessId: String,
    val pointId: String,
    val grantId: String?,
    val accessRevision: Long,
) {
    init {
        require(businessId.isNotBlank() && pointId.isNotBlank())
        require(grantId == null || grantId.isNotBlank())
    }
}

data class WorkAccess(val binding: PointBinding, val capabilities: Set<String>, val displayName: String? = null, val shopId: String? = null) {
    fun permits(expected: PointBinding, capability: String): Boolean =
        binding == expected && capability.isNotBlank() && capability in capabilities
}

fun interface WorkAccessRepository {
    suspend fun currentPoints(): Result<List<WorkAccess>>
}
