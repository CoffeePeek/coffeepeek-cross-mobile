@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.coffeepeek.admin.di.profile

import com.coffeepeek.admin.di.media.IosCatalogueMedia
import com.coffeepeek.admin.utils.PhotoPickerController
import com.coffeepeek.feature.profile.domain.ProfileSocialNetwork
import com.coffeepeek.feature.profile.impl.NativeEditProfileSession
import com.coffeepeek.feature.profile.impl.NativeEditProfileState
import com.coffeepeek.feature.settings.api.LanguagePort
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collect
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.create
import platform.UIKit.UIImage

class IosEditProfile internal constructor(
    private val session: NativeEditProfileSession, private val language: LanguagePort,
    private val media: IosCatalogueMedia, private val photos: () -> PhotoPickerController?,
    private val onBack: () -> Unit, private val onDeletion: () -> Unit,
) {
    internal val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mediaScope = CoroutineScope(scope.coroutineContext + SupervisorJob(scope.coroutineContext[Job]))
    internal val screenVisible = MutableStateFlow(false)
    private val preparing = MutableStateFlow(false)
    private var presenter: () -> platform.UIKit.UIViewController? = { null }
    private var onDispose: () -> Unit = {}
    private var released = false
    private var closed = false
    fun current() = session.current().iosState(preparing.value)
    fun languageTag() = language.current().languageTag
    fun bindPresenter(host: () -> platform.UIKit.UIViewController?) { if (!closed) presenter = host }
    internal fun presentationHost() = presenter().takeIf { !closed && session.isCurrent() }
    internal fun bindDisposal(dispose: () -> Unit) {
        if (released) dispose() else onDispose = dispose
    }
    fun setVisible(visible: Boolean) { screenVisible.value = visible && !closed && session.isCurrent() }
    fun observe(onState: (IosEditProfileState) -> Unit, onLanguage: (String) -> Unit): IosEditProfileObservation {
        return IosEditProfileObservation(
            scope.launch { combine(session.state, preparing) { state, loading -> state.iosState(loading) }.collect(onState) },
            scope.launch { language.observe().collect { onLanguage(it.languageTag) } },
        )
    }
    fun usernameChanged(value: String) = session.usernameChanged(value)
    fun aboutChanged(value: String) = session.aboutChanged(value)
    fun cityChanged(name: String) = session.cityChanged(name)
    /** [network] is [IosEditProfileSocial.network]. */
    fun socialChanged(network: String, value: String) = session.socialChanged(ProfileSocialNetwork.valueOf(network), value)
    fun loadCities() = session.loadCities()
    fun save() { if (!preparing.value) session.save() }
    fun confirmUsername() = session.confirmUsername()
    fun cancelUsername() = session.cancelUsername()
    fun dismissError() = session.dismissError()
    fun reload() = session.reload()
    fun back() { if (!closed && !session.current().saving) onBack() }
    fun deleteAccount() { if (session.isCurrent() && !session.current().saving) onDeletion() }
    fun choosePhoto(camera: Boolean) {
        if (!session.isCurrent() || session.current().saving || preparing.value) return
        val picker = photos() ?: return
        if (camera) picker.takePhoto() else picker.pickFromGallery()
    }
    fun loadImage(url: String, onImage: (UIImage?) -> Unit): IosEditProfileObservation {
        return IosEditProfileObservation(mediaScope.launch {
            try { media.observeImage(url, session::isCurrent).collect { onImage(it.takeIf { session.isCurrent() }) } }
            catch (cancelled: CancellationException) {
                onImage(null)
                throw cancelled
            }
        })
    }
    internal fun photoLoading(value: Boolean) { if (!closed) preparing.value = value }
    internal fun revoke() {
        session.close()
        preparing.value = false
        screenVisible.value = false
        mediaScope.cancel()
        releaseOwner()
    }
    fun close() {
        if (closed) return
        closed = true
        revoke()
        presenter = { null }
        scope.cancel()
    }
    private fun releaseOwner() {
        if (released) return
        released = true
        val release = onDispose
        onDispose = {}
        release()
    }
}

class IosEditProfileObservation internal constructor(private vararg val jobs: Job) {
    fun cancel() = jobs.forEach { it.cancel() }
}

data class IosEditProfileState(
    val username: String, val about: String, val avatarUrl: String?, val avatar: NSData?,
    val loading: Boolean, val saving: Boolean, val canSave: Boolean, val revoked: Boolean, val photoLoading: Boolean,
    val usernameErrorKey: String?, val aboutErrorKey: String?, val usernameToConfirm: String?,
    val errorTitleKey: String?, val errorMessageKey: String?, val retryAtUtc: String?, val loadFailed: Boolean,
    val city: String, val cityIcon: UIImage, val cities: List<String>, val citiesFailed: Boolean,
    val socials: List<IosEditProfileSocial>,
)

/** A template [icon], the username without `@` and the text key of what is wrong with it. */
data class IosEditProfileSocial(val network: String, val username: String, val errorKey: String?, val icon: UIImage)

private fun ProfileSocialNetwork.usernameErrorKey() =
    if (this == ProfileSocialNetwork.Telegram) "profile_edit_telegram_invalid" else "profile_edit_social_invalid"

private fun NativeEditProfileState.iosState(photoLoading: Boolean): IosEditProfileState {
    val bytes = avatar?.bytes
    val data = bytes?.takeIf { it.isNotEmpty() }?.usePinned { NSData.create(it.addressOf(0), bytes.size.toULong()) }
    return IosEditProfileState(username, about, avatarUrl, data, loading, saving, canSave && !photoLoading,
        revoked, photoLoading, usernameErrorKey, aboutErrorKey, usernameToConfirm,
        errorTitleKey, errorMessageKey, retryAtUtc, loadFailed,
        details.city, profileCityIcon, cities, citiesFailed, ProfileSocialNetwork.entries.map {
            IosEditProfileSocial(it.name, details.socials[it].orEmpty(), it.usernameErrorKey().takeIf { _ -> it in invalidSocials }, it.nativeIcon())
        })
}
