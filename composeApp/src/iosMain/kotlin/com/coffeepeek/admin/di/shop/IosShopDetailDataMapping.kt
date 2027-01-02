package com.coffeepeek.admin.di.shop


import com.coffeepeek.feature.shop.impl.ui.ShopDetailIosState
import com.coffeepeek.feature.shop.impl.ui.ShopDetailIosDetails
import com.coffeepeek.feature.shop.impl.ui.ShopDetailIosPhoto
import com.coffeepeek.feature.shop.impl.ui.ShopDetailIosRoaster
import com.coffeepeek.feature.shop.impl.ui.ShopDetailIosSchedule
import com.coffeepeek.feature.shop.impl.ui.ShopDetailIosMenu
import com.coffeepeek.feature.shop.impl.ui.ShopDetailIosMenuItem
import com.coffeepeek.feature.shop.impl.ui.ShopDetailIosContact
import com.coffeepeek.feature.shop.impl.ui.ShopDetailIosPriceTier
import com.coffeepeek.feature.shop.impl.ui.ShopDetailIosWaveTier

internal fun ShopDetailIosState.toNative() = IosShopDetailData(
    generation, loading, hasError,
    loggedIn, favorite, favoriteEnabled,
    favoriteBusy, favoriteSelection, favoriteLabel,
    wantToTry, wantToTryBusy, wantToTryLabel,
    scheduleExpanded, featuresExpanded, priceInfoVisible, waveInfoVisible,
    message, details?.toNative(), labels,
    checkInDates,
)

internal fun ShopDetailIosDetails.toNative() = IosShopDetails(
    id, slug, title,
    description, address, distance,
    kind, rating, reviews,
    isOpen, canRoute, photos.map { it.toNative() },
    roasters.map { it.toNative() }, shelf.map { IosShopDetailCoffee(it.slug, it.name, it.roaster, it.weights) }, beans, equipment,
    scheduleStatus, schedule.map { it.toNative() }, menu?.toNative(),
    contacts.map { it.toNative() }, features.map { IosShopDetailFeature(it.name, it.icon) }, featureToggle,
    priceValue, priceTiers.map { it.toNative() },
    waveValue, waveTiers.map { it.toNative() },
    similar.map { IosShopDetailSimilar(it.slug, it.title, it.address, it.photo, it.rating, it.reviewCount) },
)

internal fun ShopDetailIosPhoto.toNative() = IosShopDetailPhoto(
    id, url, label,
)

internal fun ShopDetailIosRoaster.toNative() = IosShopDetailRoaster(
    id, name, photo,
    label,
)

internal fun ShopDetailIosSchedule.toNative() = IosShopDetailSchedule(
    day, hours, today,
)

internal fun ShopDetailIosMenu.toNative() = IosShopDetailMenu(
    groups.map { group -> group.map { it.toNative() } }, photos.map { it.toNative() }, updatedLabel,
)

internal fun ShopDetailIosMenuItem.toNative() = IosShopDetailMenuItem(
    id, title, amount,
    currency, priceLabel,
)

internal fun ShopDetailIosContact.toNative() = IosShopDetailContact(
    kind, title, target,
    copyable, label,
)

internal fun ShopDetailIosPriceTier.toNative() = IosShopDetailPriceTier(
    count, label, selected,
)

internal fun ShopDetailIosWaveTier.toNative() = IosShopDetailWaveTier(
    numeral, label, selected,
)
