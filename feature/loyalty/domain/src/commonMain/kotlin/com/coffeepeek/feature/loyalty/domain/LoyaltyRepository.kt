package com.coffeepeek.feature.loyalty.domain

fun interface LoyaltyRepository {
    suspend fun programByShop(slug: String): Result<PublicProgram?>
}

enum class ProgramStatus { Active, Paused }

data class PublicProgram(
    val id: String,
    val name: String,
    val status: ProgramStatus,
    val threshold: Int,
    val stampPointIds: Set<String>,
    val shopPointId: String,
    val shopId: String? = null,
) {
    init {
        require(id.isNotBlank() && name.isNotBlank() && threshold > 0 && shopPointId.isNotBlank())
    }

    val localThreshold: Int? get() = threshold.takeIf { shopPointId in stampPointIds }
}
