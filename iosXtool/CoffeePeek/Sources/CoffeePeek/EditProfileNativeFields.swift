import ComposeApp
import SwiftUI
import UIKit

struct EditProfileNativeFields: View {
    let state: IosEditProfileState
    let strings: EditProfileNativeStrings
    let actions: EditProfileNativeActions
    @State private var username: String
    @State private var about: String
    @FocusState private var focus: Field?
    private enum Field { case username, about }

    init(state: IosEditProfileState, strings: EditProfileNativeStrings, actions: EditProfileNativeActions) {
        self.state = state
        self.strings = strings
        self.actions = actions
        _username = State(initialValue: state.username)
        _about = State(initialValue: state.about)
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 24) {
            field(title: "profile_edit_username_label", issue: state.usernameErrorKey, count: username.utf16.count, limit: 64) {
                TextField(strings["profile_edit_username_placeholder"], text: $username)
                    .textContentType(.nickname).textInputAutocapitalization(.words)
                    .submitLabel(.next).focused($focus, equals: .username)
                    .onSubmit { focus = .about }
                    .padding(.horizontal, 16).frame(minHeight: 48)
            }
            field(title: "profile_edit_about_label", issue: state.aboutErrorKey, count: about.utf16.count, limit: 600) {
                TextField(strings["profile_edit_about_placeholder"], text: $about, axis: .vertical)
                    .lineLimit(4...8).textInputAutocapitalization(.sentences)
                    .focused($focus, equals: .about).padding(16)
            }
        }
        .disabled(state.saving)
        .onChange(of: username) { _, value in
            let limited = limitedText(value, to: 64)
            if limited != value { username = limited }
            if limited != state.username { actions.username(limited) }
        }
        .onChange(of: about) { _, value in
            let limited = limitedText(value, to: 600)
            if limited != value { about = limited }
            if limited != state.about { actions.about(limited) }
        }
        .onChange(of: state.username) { _, value in if value != username { username = value } }
        .onChange(of: state.about) { _, value in if value != about { about = value } }
        .onChange(of: state.saving) { _, saving in if saving { focus = nil } }
        .onChange(of: state.usernameToConfirm) { _, value in if value != nil { focus = nil } }
    }

    private func limitedText(_ value: String, to limit: Int) -> String {
        var result = value
        while result.utf16.count > limit { result.removeLast() }
        return result
    }

    private func field<Content: View>(title: String, issue: String?, count: Int, limit: Int,
                                      @ViewBuilder content: () -> Content) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(strings[title]).font(CoffeePeekNativeStyle.font(.callout, weight: "Medium"))
                .foregroundStyle(CoffeePeekNativeStyle.secondary)
            content().font(CoffeePeekNativeStyle.font(.body)).textFieldStyle(.plain)
                .background(CoffeePeekNativeStyle.surface, in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusCard))
                .overlay(RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusCard).strokeBorder(issue == nil ? CoffeePeekNativeStyle.border : CoffeePeekNativeStyle.error))
                .accessibilityLabel(strings[title])
            HStack(alignment: .top) {
                if let issue { Text(strings[issue]).foregroundStyle(CoffeePeekNativeStyle.error) }
                Spacer(minLength: 8)
                Text("\(count)/\(limit)").foregroundStyle(CoffeePeekNativeStyle.secondary)
            }.font(CoffeePeekNativeStyle.font(.small))
        }
    }
}

/// City and social networks of the public profile. Every field is optional.
struct EditProfileNativeDetails: View {
    let state: IosEditProfileState
    let strings: EditProfileNativeStrings
    let actions: EditProfileNativeActions

    var body: some View {
        VStack(alignment: .leading, spacing: 24) {
            VStack(alignment: .leading, spacing: 8) {
                title("profile_edit_city_label")
                city
                if state.citiesFailed { citiesRetry }
            }
            VStack(alignment: .leading, spacing: 8) {
                title("profile_edit_socials_label")
                ForEach(state.socials, id: \.network) { social in
                    EditProfileNativeSocialField(social: social, saving: state.saving, strings: strings) { actions.social(social.network, $0) }
                }
            }
        }
        .disabled(state.saving)
    }

    private func title(_ key: String) -> some View {
        Text(strings[key]).font(CoffeePeekNativeStyle.font(.callout, weight: "Medium"))
            .foregroundStyle(CoffeePeekNativeStyle.secondary)
    }

    private var city: some View {
        Menu {
            Picker(strings["profile_edit_city_label"], selection: Binding(get: { state.city }, set: { actions.city($0) })) {
                Text(strings["profile_edit_city_none"]).tag("")
                // A saved city stays visible even while the list is unavailable.
                if !state.city.isEmpty && !state.cities.contains(state.city) { Text(state.city).tag(state.city) }
                ForEach(state.cities, id: \.self) { Text($0).tag($0) }
            }
        } label: {
            HStack(spacing: 10) {
                editProfileFieldIcon(state.cityIcon)
                Text(state.city.isEmpty ? strings["profile_edit_city_placeholder"] : state.city)
                    .foregroundStyle(state.city.isEmpty ? CoffeePeekNativeStyle.secondary : CoffeePeekNativeStyle.foreground)
                Spacer(minLength: 8)
                Image(systemName: "chevron.up.chevron.down").font(.system(size: 13)).foregroundStyle(CoffeePeekNativeStyle.secondary)
            }
            .font(CoffeePeekNativeStyle.font(.body)).padding(.horizontal, 16).frame(minHeight: 48)
            .editProfileFieldSurface(invalid: false)
        }
        .disabled(state.cities.isEmpty && state.city.isEmpty)
        .accessibilityLabel(strings["profile_edit_city_label"])
        .accessibilityValue(state.city)
    }

    private var citiesRetry: some View {
        HStack {
            Text(strings["profile_edit_city_failed"]).foregroundStyle(CoffeePeekNativeStyle.error)
            Spacer(minLength: 8)
            Button(strings["profile_retry"], action: actions.loadCities).frame(minHeight: 44)
        }.font(CoffeePeekNativeStyle.font(.small))
    }
}

/// Keeps its own text while typing; the shared model reduces a pasted profile link to a username.
private struct EditProfileNativeSocialField: View {
    let social: IosEditProfileSocial
    let saving: Bool
    let strings: EditProfileNativeStrings
    let change: (String) -> Void
    @State private var text = ""
    @FocusState private var focused: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack(spacing: 10) {
                editProfileFieldIcon(social.icon)
                TextField(strings["profile_edit_social_placeholder"], text: $text)
                    .textFieldStyle(.plain).textInputAutocapitalization(.never).autocorrectionDisabled()
                    .keyboardType(.URL).submitLabel(.done).focused($focused)
                    .accessibilityLabel(social.network)
            }
            .font(CoffeePeekNativeStyle.font(.body)).padding(.horizontal, 16).frame(minHeight: 48)
            .editProfileFieldSurface(invalid: social.errorKey != nil)
            if let errorKey = social.errorKey {
                Text(strings[errorKey]).font(CoffeePeekNativeStyle.font(.small))
                    .foregroundStyle(CoffeePeekNativeStyle.error)
            }
        }
        .onAppear { text = social.username }
        .onChange(of: text) { _, value in if value != social.username { change(value) } }
        .onChange(of: social.username) { _, value in if value != text { text = value } }
        .onChange(of: saving) { _, saving in if saving { focused = false } }
    }
}

@MainActor
private func editProfileFieldIcon(_ image: UIImage) -> some View {
    Image(uiImage: image).renderingMode(.template).resizable().scaledToFit().frame(width: 22, height: 22)
        .foregroundStyle(CoffeePeekNativeStyle.secondary).accessibilityHidden(true)
}

private extension View {
    func editProfileFieldSurface(invalid: Bool) -> some View {
        background(CoffeePeekNativeStyle.surface, in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusCard))
            .overlay(RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusCard)
                .strokeBorder(invalid ? CoffeePeekNativeStyle.error : CoffeePeekNativeStyle.border))
    }
}

struct EditProfileNativeAvatar: View {
    let state: IosEditProfileState
    let strings: EditProfileNativeStrings
    let load: (String, @escaping (UIImage?) -> Void) -> IosEditProfileObservation?
    let onPick: () -> Void
    @State private var remote: UIImage?
    @State private var observation: IosEditProfileObservation?
    private var image: UIImage? { state.avatar.flatMap { UIImage(data: $0 as Data) } ?? remote }

    var body: some View {
        Button(action: onPick) {
            ZStack(alignment: .bottomTrailing) {
                ZStack {
                    Circle().fill(CoffeePeekNativeStyle.accent.gradient)
                    if let image { Image(uiImage: image).resizable().scaledToFill() }
                    else { Text(String(state.username.prefix(2)).uppercased()).font(CoffeePeekNativeStyle.font(.title3)) }
                    if state.photoLoading { CoffeePeekNativeLoader(color: .black, size: 24) }
                }.frame(width: 96, height: 96).clipShape(Circle())
                Image(systemName: "camera").font(.system(size: 16)).frame(width: 32, height: 32)
                    .background(CoffeePeekNativeStyle.surface, in: Circle())
                    .overlay(Circle().strokeBorder(CoffeePeekNativeStyle.border))
            }
        }.buttonStyle(.plain).disabled(state.saving || state.photoLoading)
            .accessibilityLabel(strings["profile_edit_change_photo"])
            .onAppear(perform: observeImage)
            .onChange(of: state.avatarUrl) { _, _ in observeImage() }
            .onDisappear { observation?.cancel(); observation = nil }
    }
    private func observeImage() {
        observation?.cancel()
        observation = nil
        remote = nil
        if let url = state.avatarUrl { observation = load(url) { remote = $0 } }
    }
}

#Preview("Edit fields light") {
    EditProfileNativeFields(state: editProfilePreviewState, strings: .init(languageTag: "ru"), actions: .init()).padding()
}
#Preview("Edit fields dark") {
    EditProfileNativeFields(state: editProfilePreviewState, strings: .init(languageTag: "ru"), actions: .init()).padding().preferredColorScheme(.dark)
}

#Preview("Edit details light") {
    EditProfileNativeDetails(state: editProfilePreviewState, strings: .init(languageTag: "ru"), actions: .init()).padding()
}
#Preview("Edit details dark") {
    EditProfileNativeDetails(state: editProfilePreviewState, strings: .init(languageTag: "be"), actions: .init()).padding().preferredColorScheme(.dark)
}

#Preview("Edit avatar light") {
    EditProfileNativeAvatar(state: editProfilePreviewState, strings: .init(languageTag: "ru"), load: { _, _ in nil }, onPick: {}).padding()
}
#Preview("Edit avatar dark") {
    EditProfileNativeAvatar(state: editProfilePreviewState, strings: .init(languageTag: "ru"), load: { _, _ in nil }, onPick: {}).padding().preferredColorScheme(.dark)
}
