package com.coffeepeek.admin.di.loyalty

import com.coffeepeek.admin.locator.Locator
import com.coffeepeek.admin.ui.loyaltyQrLink
import com.coffeepeek.core.network.ApiClients
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.loyalty.api.LoyaltyScans
import com.coffeepeek.feature.loyalty.data.createLoyaltyVisitRepository
import com.coffeepeek.feature.loyalty.data.createLoyaltyWorkRepository
import com.coffeepeek.feature.loyalty.impl.ui.LoyaltyShopQrViewModel
import com.coffeepeek.feature.loyalty.impl.ui.LoyaltyVisitShop
import com.coffeepeek.feature.loyalty.impl.ui.LoyaltyVisitViewModel
import com.coffeepeek.feature.loyalty.impl.ui.LoyaltyWorkViewModel
import com.coffeepeek.feature.loyalty.impl.ui.model.LoyaltyShopChoice
import com.coffeepeek.room.model.Setting
import com.coffeepeek.room.repository.SettingRepository
import org.koin.dsl.module

/** [settings] is not a Koin definition anywhere in the app, so the module takes it directly. */
internal fun loyaltyModule(settings: () -> SettingRepository = { Locator.database.settingRepository }) = module {
    single { LoyaltyScans() }
    single { LoyaltyViewModels(get(), get(), get(), settings()) }
}

internal typealias LoyaltyAccount = Pair<String, Long>

/** Each model belongs to the account that is signed in when it is created; callers key it by [LoyaltyAccount]. */
internal class LoyaltyViewModels(
    private val clients: ApiClients, private val sessions: SessionReader,
    private val scans: LoyaltyScans, private val settings: SettingRepository,
) {
    fun visit(shopSlug: String) = LoyaltyVisitViewModel(LoyaltyVisitShop(shopSlug, ::loyaltyQrLink),
        createLoyaltyVisitRepository(clients.client, sessions::loyaltyAccount), scans)

    fun work() = LoyaltyWorkViewModel(workRepository())

    fun shopQr(account: LoyaltyAccount) = LoyaltyShopQrViewModel(workRepository(), SavedShopChoice(settings, account.first))

    private fun workRepository() = createLoyaltyWorkRepository(clients.client, sessions::loyaltyAccount)
}

private class SavedShopChoice(private val settings: SettingRepository, userId: String) : LoyaltyShopChoice {
    private val key = "loyalty_qr_shop:$userId"
    override suspend fun load(): String? = settings.read(key)?.value
    override suspend fun save(shopId: String) = settings.save(Setting(key, shopId))
}

internal fun SessionReader.loyaltyAccount(): LoyaltyAccount? {
    val generation = accountGeneration()
    return peekSession()?.takeIf(::isActiveSession)?.userId
        ?.takeIf(String::isNotBlank)?.let { it to generation }
}
