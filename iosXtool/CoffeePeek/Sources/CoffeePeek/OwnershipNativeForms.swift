import ComposeApp
import SwiftUI
import UIKit

struct OwnershipNativeClaimForm: View {
    let state: IosOwnershipState
    let strings: OwnershipNativeStrings
    let send: (OwnershipNativeIntent) -> Void
    let imageLoader: CoffeePeekCardImageLoader
    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            Text(strings["ownership_claim_hint"]).font(CoffeePeekNativeStyle.font(.body))
            input("Contact", value: state.contact)
            input("Evidence", value: state.evidence)
            OwnershipNativePhotos(keys: state.evidencePhotos, title: strings["ownership_evidence_photos"],
                maximum: 3, evidence: true, enabled: !state.busy, strings: strings, send: send, imageLoader: imageLoader)
            Text(strings["ownership_limits"]).font(CoffeePeekNativeStyle.font(.callout)).foregroundStyle(CoffeePeekNativeStyle.secondary)
            CoffeePeekNativeActionButton(title: strings["ownership_submit"], enabled: !state.busy) { send(.action("submit")) }
        }
    }
    private func input(_ field: String, value: String) -> some View {
        OwnershipNativeInput(title: strings.field(field), value: value, multiline: field == "Evidence",
            contact: field == "Contact", enabled: !state.busy) { send(.claimText(field, $0)) }
    }

}

struct OwnershipNativeEditor: View {
    let state: IosOwnershipState
    let strings: OwnershipNativeStrings
    let send: (OwnershipNativeIntent) -> Void
    let imageLoader: CoffeePeekCardImageLoader
    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            Text(strings["ownership_editor_hint"]).font(CoffeePeekNativeStyle.font(.callout)).foregroundStyle(CoffeePeekNativeStyle.secondary)
            ForEach(state.fields, id: \.name) { field in
                OwnershipNativeInput(title: strings.field(field.name), value: field.value, multiline: field.name == "About",
                    contact: ["Phone", "Email", "Site", "Instagram", "Latitude", "Longitude"].contains(field.name),
                    keyboard: field.name == "Email" ? .emailAddress : field.name == "Phone" ? .phonePad :
                        ["Latitude", "Longitude"].contains(field.name) ? .numbersAndPunctuation :
                        ["Site", "Instagram"].contains(field.name) ? .URL : .default,
                    enabled: !state.busy) { send(.profileText(field.name, $0)) }
            }
            OwnershipNativePhotos(keys: state.editorPhotos, title: strings["ownership_photos"], maximum: 10,
                evidence: false, enabled: !state.busy && !state.reloadRequired, strings: strings, send: send, imageLoader: imageLoader)
            CoffeePeekNativeActionButton(title: strings["ownership_save"], enabled: state.dirty && !state.busy && !state.reloadRequired) { send(.action("askSave")) }
        }
    }
}

struct OwnershipNativeClaimDetails: View {
    let claim: IosOwnershipClaim
    let strings: OwnershipNativeStrings
    let imageLoader: CoffeePeekCardImageLoader
    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            Text(claim.title).font(CoffeePeekNativeStyle.font(.title3))
            Text(claim.slug)
            Text(strings.status(claim.status)).foregroundStyle(CoffeePeekNativeStyle.secondaryAccent)
            Text(strings[claim.access ? "ownership_access_yes" : "ownership_access_no"])
            VStack(alignment: .leading, spacing: 12) {
                detail("ownership_contact", claim.contact)
                detail("ownership_evidence", claim.evidence)
                if let created = claim.created { detail("ownership_claim_created", created) }
            }.padding(16).frame(maxWidth: .infinity, alignment: .leading)
                .background(CoffeePeekNativeStyle.surface, in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusBlock))
            ForEach(claim.photos, id: \.self) { key in
                CoffeePeekCardImage(url: key, symbol: nil, fits: true, loadImage: imageLoader).frame(height: 160)
            }
            if claim.status != "Pending" {
                VStack(alignment: .leading, spacing: 12) {
                    detail("ownership_decision", claim.decision ?? strings["ownership_no_reason"])
                    if let reviewed = claim.reviewed { Text(reviewed) }
                }.padding(16).frame(maxWidth: .infinity, alignment: .leading)
                    .background(CoffeePeekNativeStyle.surface, in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusBlock))
            }
        }
    }
    private func detail(_ key: String, _ value: String) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(strings[key]).font(CoffeePeekNativeStyle.font(.headline))
            Text(value).textSelection(.enabled)
        }.frame(maxWidth: .infinity, alignment: .leading)
    }
}

private struct OwnershipNativeInput: View {
    let title: String
    let value: String
    var multiline = false
    var contact = false
    var keyboard: UIKeyboardType = .default
    let enabled: Bool
    let changed: (String) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(title).font(CoffeePeekNativeStyle.font(.callout, weight: "Medium"))
                .foregroundStyle(CoffeePeekNativeStyle.secondary).padding(.leading, 4)
            TextField(title, text: Binding(get: { value }, set: changed),
                prompt: Text(title).foregroundStyle(CoffeePeekNativeStyle.secondary),
                axis: multiline ? .vertical : .horizontal)
                .lineLimit(multiline ? 3...8 : 1...1)
                .textInputAutocapitalization(contact ? .never : .sentences)
                .autocorrectionDisabled(contact).keyboardType(keyboard)
                .coffeePeekNativeInputSurface().accessibilityLabel(title)
                .disabled(!enabled).opacity(enabled ? 1 : 0.5)
        }
    }
}

struct OwnershipNativePhotos: View {
    let keys: [String]
    let title: String
    let maximum: Int
    let evidence: Bool
    let enabled: Bool
    let strings: OwnershipNativeStrings
    let send: (OwnershipNativeIntent) -> Void
    let imageLoader: CoffeePeekCardImageLoader
    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(title).font(CoffeePeekNativeStyle.font(.body))
            CoffeePeekPhotoAttachmentGrid(count: keys.count, editable: enabled, viewable: false, managesPhotos: enabled,
                showAdd: keys.count < maximum, preparing: false, revision: keys.map { AnyHashable($0) },
                labels: labels, presentsSourceMenu: false, open: { _ in },
                move: { send(.movePhoto($0, $1, evidence)) }, remove: { send(.removePhoto($0, evidence)) },
                add: { _ in send(.addPhotos) }) { index in
                    CoffeePeekCardImage(url: keys[index], symbol: nil, fits: false, loadImage: imageLoader)
                }
        }
    }
    private var labels: CoffeePeekPhotoAttachmentLabels {
        CoffeePeekPhotoAttachmentLabels(add: strings["ownership_photo_add"], sourceTitle: title,
            gallery: "", camera: "", cancel: strings["ownership_cancel"],
            description: { title + " " + String($0 + 1) }, remove: { _ in strings["ownership_photo_remove"] },
            earlier: strings["ownership_photo_previous"], later: strings["ownership_photo_next"])
    }
}

@MainActor
private func ownershipFormPreview(_ editor: Bool) -> some View {
    ScrollView {
        if editor { OwnershipNativeEditor(state: ownershipPreviewState("Editor"), strings: OwnershipNativeStrings("ru"), send: { _ in }, imageLoader: { _, _ in nil }).padding() }
        else { OwnershipNativeClaimForm(state: ownershipPreviewState("Submit"), strings: OwnershipNativeStrings("ru"), send: { _ in }, imageLoader: { _, _ in nil }).padding() }
    }.foregroundStyle(CoffeePeekNativeStyle.foreground).background(CoffeePeekNativeStyle.background)
}
#Preview("Claim form light") { ownershipFormPreview(false).preferredColorScheme(.light) }
#Preview("Claim form dark") { ownershipFormPreview(false).preferredColorScheme(.dark) }
#Preview("Business editor light") { ownershipFormPreview(true).preferredColorScheme(.light) }
#Preview("Business editor dark") { ownershipFormPreview(true).preferredColorScheme(.dark) }
#Preview("Claim detail light") {
    ScrollView { OwnershipNativeClaimDetails(claim: ownershipPreviewClaim(), strings: OwnershipNativeStrings("ru"), imageLoader: { _, _ in nil }).padding() }.preferredColorScheme(.light)
}
#Preview("Claim detail dark") {
    ScrollView { OwnershipNativeClaimDetails(claim: ownershipPreviewClaim(), strings: OwnershipNativeStrings("ru"), imageLoader: { _, _ in nil }).padding() }.preferredColorScheme(.dark)
}

#Preview("Ownership claim large text") {
    ownershipFormPreview(false).dynamicTypeSize(.accessibility2).preferredColorScheme(.dark)
}
#Preview("Ownership editor large text") {
    ownershipFormPreview(true).dynamicTypeSize(.accessibility2).preferredColorScheme(.light)
}
