package com.coffeepeek.feature.contributions.impl.change

import com.coffeepeek.feature.contributions.domain.model.Availability
import com.coffeepeek.feature.contributions.domain.model.Catalogs
import com.coffeepeek.feature.contributions.domain.model.ChangeDraft
import com.coffeepeek.feature.contributions.domain.model.ChangeRequest
import com.coffeepeek.feature.contributions.domain.model.ChangeSection
import com.coffeepeek.feature.contributions.domain.model.Contacts
import com.coffeepeek.feature.contributions.domain.model.MenuEntry
import com.coffeepeek.feature.contributions.domain.model.PendingPhoto
import com.coffeepeek.feature.contributions.domain.model.ShopPhotoRef
import com.coffeepeek.feature.contributions.domain.model.UploadedPhoto
import com.coffeepeek.feature.contributions.domain.rules.ContactIssue
import com.coffeepeek.feature.contributions.domain.rules.ContributionLimits
import com.coffeepeek.feature.contributions.domain.rules.issue
import com.coffeepeek.feature.contributions.domain.rules.validateContacts

internal enum class EditorLoadError { Stale, SignInRequired, NotFound, Failed }

internal sealed interface EditorSubmit {
    data object Idle : EditorSubmit
    data object Sending : EditorSubmit
    data class Done(val request: ChangeRequest) : EditorSubmit

    /** [serverMessage] is the server's own wording; null shows the default text. */
    data class Failed(val serverMessage: String?) : EditorSubmit
}

internal data class MenuRowState(val slug: String, val name: String, val availability: Availability = Availability.Unknown, val priceText: String = "")

internal data class ChangeEditorState(
    val section: ChangeSection,
    /** Null until the first answer about the account; a guest cannot send a change. */
    val signedIn: Boolean? = null,
    val isLoading: Boolean = true,
    val loadError: EditorLoadError? = null,
    val loadMessage: String? = null,
    val shopTitle: String = "",
    val catalogs: Catalogs = Catalogs(),
    val description: String = "",
    val phone: String = "",
    val email: String = "",
    val website: String = "",
    val instagram: String = "",
    val retainedPhotos: List<ShopPhotoRef> = emptyList(),
    val newPhotos: List<PendingPhoto> = emptyList(),
    /** Photos of the earlier request that are already stored; they are sent again without a new upload. */
    val uploadedPhotos: List<UploadedPhoto> = emptyList(),
    val tagIds: Set<String> = emptySet(),
    val roasterIds: Set<String> = emptySet(),
    val equipmentIds: Set<String> = emptySet(),
    val brewMethodIds: Set<String> = emptySet(),
    val shelf: ShelfEditor = ShelfEditor(),
    val menuRows: List<MenuRowState> = emptyList(),
    val menuInputRevision: Long? = null,
    val retainedMenuPhotos: List<ShopPhotoRef> = emptyList(),
    val newMenuPhotos: List<PendingPhoto> = emptyList(),
    val uploadedMenuPhotos: List<UploadedPhoto> = emptyList(),
    val submit: EditorSubmit = EditorSubmit.Idle,
    /** Any user edit since the last load; a back press asks for a discard confirmation while it is set. */
    val dirty: Boolean = false,
) {
    val contacts: Contacts get() = Contacts(phone.trimmed(), email.trimmed(), website.trimmed(), instagram.trimmed())
    val contactIssues: Set<ContactIssue> get() = validateContacts(contacts)
    val descriptionTooLong: Boolean get() = description.length > ContributionLimits.DESCRIPTION
    val photoCount: Int get() = retainedPhotos.size + newPhotos.size + uploadedPhotos.size
    val menuPhotoCount: Int get() = retainedMenuPhotos.size + newMenuPhotos.size + uploadedMenuPhotos.size
    val busy: Boolean get() = submit == EditorSubmit.Sending || submit is EditorSubmit.Done
    val canSubmit: Boolean get() = signedIn == true && !isLoading && loadError == null && !busy && toDraft("").issue() == null

    /** What is sent for [section] only, for the shop [slug]; another section's fields never travel with it. */
    fun toDraft(slug: String): ChangeDraft = when (section) {
        ChangeSection.Description -> ChangeDraft.Description(slug, description)
        ChangeSection.Contacts -> ChangeDraft.ContactsChange(slug, contacts)
        ChangeSection.Photos -> ChangeDraft.Photos(slug, retainedPhotos.map { it.id }, newPhotos, uploadedPhotos)
        ChangeSection.Tags -> ChangeDraft.Selection(slug, section, tagIds.toList())
        ChangeSection.Roasters -> ChangeDraft.Selection(slug, section, roasterIds.toList())
        ChangeSection.Equipment -> ChangeDraft.Selection(slug, section, equipmentIds.toList())
        ChangeSection.BrewMethods -> ChangeDraft.Selection(slug, section, brewMethodIds.toList())
        ChangeSection.CoffeeShelf -> ChangeDraft.CoffeeShelf(slug, shelf.patch())
        ChangeSection.Menu -> ChangeDraft.Menu(
            slug, menuRows.map { MenuEntry(it.slug, it.availability, it.priceText.replace(',', '.').toDoubleOrNull()) },
            retainedMenuPhotos.map { it.id }, newMenuPhotos, uploadedMenuPhotos, menuInputRevision,
        )
    }
}

private fun String.trimmed(): String? = trim().takeIf(String::isNotEmpty)

/**
 * One user edit over the form. Every edit arms the discard guard; a released price focus only tidies an emptied price,
 * so it is not worth a prompt of its own.
 */
internal fun ChangeEditorState.edited(action: ChangeEditorAction): ChangeEditorState {
    val next = when (action) {
        is ChangeEditorAction.Description -> copy(description = action.value.take(ContributionLimits.DESCRIPTION))
        is ChangeEditorAction.Phone -> copy(phone = action.value)
        is ChangeEditorAction.Email -> copy(email = action.value)
        is ChangeEditorAction.Website -> copy(website = action.value)
        is ChangeEditorAction.Instagram -> copy(instagram = action.value)
        is ChangeEditorAction.Toggle -> withToggled(action.id)
        is ChangeEditorAction.AddPhotos -> copy(newPhotos = newPhotos + action.photos.take((ContributionLimits.SHOP_PHOTOS - photoCount).coerceAtLeast(0)))
        is ChangeEditorAction.RemoveRetainedPhoto -> copy(retainedPhotos = retainedPhotos.filterNot { it.id == action.id })
        is ChangeEditorAction.RemoveNewPhoto -> copy(newPhotos = newPhotos.filterIndexed { i, _ -> i != action.index })
        ChangeEditorAction.RemoveUploadedPhotos -> copy(uploadedPhotos = emptyList())
        else -> editedMenu(action)
    }
    if (section == ChangeSection.CoffeeShelf) return next.copy(dirty = next.shelf.changes.isNotEmpty())
    return if (action is ChangeEditorAction.PriceFocusLost) next else next.copy(dirty = true)
}

/** The edits of the menu: its photos and the drinks. */
private fun ChangeEditorState.editedMenu(action: ChangeEditorAction): ChangeEditorState = when (action) {
    is ChangeEditorAction.AddMenuPhotos -> copy(
        newMenuPhotos = newMenuPhotos + action.photos.take((ContributionLimits.MENU_PHOTOS - menuPhotoCount).coerceAtLeast(0)),
    )
    is ChangeEditorAction.RemoveRetainedMenuPhoto -> copy(retainedMenuPhotos = retainedMenuPhotos.filterNot { it.id == action.id })
    is ChangeEditorAction.RemoveNewMenuPhoto -> copy(newMenuPhotos = newMenuPhotos.filterIndexed { i, _ -> i != action.index })
    ChangeEditorAction.RemoveUploadedMenuPhotos -> copy(uploadedMenuPhotos = emptyList())
    is ChangeEditorAction.SetAvailability -> withRow(action.slug) { copy(availability = action.availability) }
    is ChangeEditorAction.SetPrice -> withRow(action.slug) { withPrice(action.text) }
    is ChangeEditorAction.PriceFocusLost -> withRow(action.slug) { priceFocusReleased() }
    else -> this
}

private fun ChangeEditorState.withRow(slug: String, transform: MenuRowState.() -> MenuRowState) =
    copy(menuRows = menuRows.map { if (it.slug == slug) it.transform() else it })

private fun ChangeEditorState.withToggled(id: String): ChangeEditorState = when (section) {
    ChangeSection.CoffeeShelf -> copy(shelf = shelf.toggle(id))
    ChangeSection.Tags -> copy(tagIds = tagIds.toggle(id))
    ChangeSection.Roasters -> copy(roasterIds = roasterIds.toggle(id))
    ChangeSection.Equipment -> copy(equipmentIds = equipmentIds.toggle(id))
    ChangeSection.BrewMethods -> copy(brewMethodIds = brewMethodIds.toggle(id))
    else -> this
}

/** A price implies the drink is served; clearing the field keeps the last availability. */
private fun MenuRowState.withPrice(text: String): MenuRowState =
    copy(priceText = text, availability = if (text.isNotBlank()) Availability.Present else availability)

/** Once the emptied field loses focus the drink no longer implies being served; an explicit absence stays. */
private fun MenuRowState.priceFocusReleased(): MenuRowState =
    if (priceText.isBlank() && availability == Availability.Present) copy(availability = Availability.Unknown) else this

internal sealed interface ChangeEditorAction {
    data class FindPacks(val query: String) : ChangeEditorAction
    data object MorePacks : ChangeEditorAction
    data class Description(val value: String) : ChangeEditorAction
    data class Phone(val value: String) : ChangeEditorAction
    data class Email(val value: String) : ChangeEditorAction
    data class Website(val value: String) : ChangeEditorAction
    data class Instagram(val value: String) : ChangeEditorAction

    /** Toggles an item of the catalog of the editor's section. */
    data class Toggle(val id: String) : ChangeEditorAction

    data class AddPhotos(val photos: List<PendingPhoto>) : ChangeEditorAction
    data class RemoveRetainedPhoto(val id: String) : ChangeEditorAction
    data class RemoveNewPhoto(val index: Int) : ChangeEditorAction
    data object RemoveUploadedPhotos : ChangeEditorAction
    data class AddMenuPhotos(val photos: List<PendingPhoto>) : ChangeEditorAction
    data class RemoveRetainedMenuPhoto(val id: String) : ChangeEditorAction
    data class RemoveNewMenuPhoto(val index: Int) : ChangeEditorAction
    data object RemoveUploadedMenuPhotos : ChangeEditorAction
    data class SetAvailability(val slug: String, val availability: Availability) : ChangeEditorAction
    data class SetPrice(val slug: String, val text: String) : ChangeEditorAction
    data class PriceFocusLost(val slug: String) : ChangeEditorAction

    data object Reload : ChangeEditorAction
    data object Submit : ChangeEditorAction
    data object DismissFailure : ChangeEditorAction
}

internal sealed interface ChangeEditorEvent

private fun Set<String>.toggle(id: String) = if (id in this) this - id else this + id
