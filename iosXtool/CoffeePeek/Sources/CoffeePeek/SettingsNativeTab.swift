import ComposeApp
import SwiftUI

struct SettingsNativeTab: View {
    let state: IosSettingsTabState
    let strings: SettingsNativeStrings
    let open: (IosSettingsAction) -> Void
    let checkForUpdates: () -> Void
    let setPushEnabled: (Bool) -> Void
    let refreshNotifications: () -> Void
    let switchAccount: () -> Void
    var refreshNewsletter: () -> Void = {}
    var setNewsletterEnabled: (Bool, String) -> Void = { _, _ in }
    @State private var showsNewsletter = false
    var headerTopInset: CGFloat = 0

    var body: some View {
        ScrollView {
            content
                .padding(.horizontal, 16)
                .padding(.bottom, 100)
        }
        .ignoresSafeArea(.container, edges: .top)
        .settingsAppearance()
        .sheet(isPresented: $showsNewsletter) {
            SettingsNewsletterSheet(state: state.newsletter, strings: strings,
                                    change: setNewsletterEnabled, retry: refreshNewsletter)
        }
        .onChange(of: state.newsletter.generation) { _, _ in showsNewsletter = false }
    }

    private var content: some View {
        VStack(alignment: .leading, spacing: 16) {
            CoffeePeekNativeRootHeader(title: strings.text("settings_tab_title")) { EmptyView() }
                .padding(.top, headerTopInset)
            if state.showGuestCard { guestSection }
            if state.hasBusinesses { businessSection }
            if state.showAddRows { addSection }
            preferencesSection
            communicationSection
            otherSection
            if state.updateChecksEnabled { updateSection }
            Text(strings.version(state.version))
                .font(CoffeePeekNativeStyle.font(13, relativeTo: .footnote))
                .foregroundStyle(CoffeePeekNativeStyle.secondary)
        }
    }

    private var guestSection: some View {
        CoffeePeekGuestAccountCard(
            prompt: strings.text("settings_guest_prompt"), loginTitle: strings.text("settings_guest_login"),
            noAccountPrompt: strings.text("settings_guest_no_account"), registerTitle: strings.text("settings_guest_register"),
            login: { open(.login) }, register: { open(.registration) }
        )
    }

    private var businessSection: some View {
        SettingsNativeStyle.section(strings.text("ownership_account")) {
            SettingsNativeRow(
                title: strings.text(state.businessMode ? "ownership_switch_personal" : "ownership_switch_business"),
                systemImage: "business", navigates: true, action: switchAccount
            )
        }
    }

    private var addSection: some View {
        SettingsNativeStyle.section(strings.text("settings_section_add")) {
            SettingsNativeRow(
                title: strings.text("settings_add_shop"), description: strings.text("settings_add_shop_description"),
                systemImage: "plus", navigates: true
            ) { open(.shop) }
            SettingsNativeStyle.divider
            SettingsNativeRow(
                title: strings.text("settings_add_roaster"), description: strings.text("settings_add_roaster_description"),
                systemImage: "bean", navigates: true
            ) { open(.roaster) }
        }
    }

    private var preferencesSection: some View {
        SettingsNativeStyle.section(strings.text("settings_section_app"), compact: true) {
            SettingsNativeRow(
                title: strings.text("settings_city_row"),
                systemImage: "location", value: state.city ?? strings.text("settings_city_not_selected"), navigates: true, compact: true
            ) { open(.city) }
            SettingsNativeStyle.divider
            SettingsNativeRow(
                title: strings.text("settings_theme_row"),
                systemImage: "theme", value: strings.text(themeValue), navigates: true, compact: true
            ) { open(.theme) }
            SettingsNativeStyle.divider
            SettingsNativeRow(
                title: strings.text("settings_language_title"),
                systemImage: "globe", value: strings.text(languageValue), navigates: true, compact: true
            ) { open(.language) }
        }
    }

    private var communicationSection: some View {
        SettingsNativeStyle.section(strings.text("settings_section_communication"), compact: true) {
            notificationRows
            if state.newsletter.available {
                SettingsNativeStyle.divider
                SettingsNativeRow(title: strings.text("settings_newsletter_title"), systemImage: "envelope",
                                  value: strings.text(state.newsletter.statusKey), navigates: true, compact: true) {
                    showsNewsletter = true
                    if state.newsletter.status == nil { refreshNewsletter() }
                }
            }
        }
    }

    @ViewBuilder
    private var notificationRows: some View {
        let preference = state.notifications
        let title = strings.text("settings_push_row")
        let description = preference.descriptionKey == "settings_notifications_description"
            ? nil : strings.text(preference.descriptionKey)
        if preference.guest {
            SettingsNativeRow(title: title, description: description, systemImage: "bell", navigates: true, compact: true) { open(.login) }
        } else {
            SettingsNativeLabel.toggle(title, description: description, icon: "bell",
                                       isOn: Binding(get: { preference.checked }, set: { setPushEnabled($0) }), compact: true)
            .disabled(!preference.enabled)
            if let failure = preference.failureKey {
                if preference.canRetry {
                    SettingsRetryRow(
                        message: strings.text(failure), retry: strings.text("notifications_retry_settings"), action: refreshNotifications
                    )
                } else {
                    Text(strings.text(failure)).font(.footnote).foregroundStyle(.secondary)
                }
            }
        }
    }

    private var otherSection: some View {
        SettingsNativeStyle.section(strings.text("settings_section_help"), compact: true) {
            SettingsNativeRow(
                title: strings.text("settings_support"),
                systemImage: "text.bubble", navigates: true, compact: true
            ) { open(.support) }
            SettingsNativeStyle.divider
            SettingsNativeRow(
                title: strings.text("settings_policy_row"), systemImage: "lock.shield", navigates: true, compact: true
            ) { open(.usage) }
            SettingsNativeStyle.divider
            SettingsNativeRow(title: strings.text("settings_share"), systemImage: "square.and.arrow.up", compact: true) { open(.share) }
            if state.canRateApp {
                SettingsNativeStyle.divider
                SettingsNativeRow(title: strings.text("settings_rate_app"), systemImage: "star", compact: true) { open(.rate) }
            }
        }
    }

    private var updateSection: some View {
        SettingsNativeStyle.section(strings.text("settings_section_update")) {
            SettingsNativeRow(
                title: strings.text(state.checkingUpdates ? "settings_update_checking" : "settings_update_check"),
                description: state.updateAvailable ? strings.text("settings_update_available") : strings.version(state.version),
                systemImage: "arrow.down.circle", busy: state.checkingUpdates, action: checkForUpdates
            )
        }
    }

    private var languageValue: String {
        state.languageTag == "be" ? "settings_language_belarusian" : "settings_language_russian"
    }

    private var themeValue: String {
        switch state.theme {
        case .dark: "settings_theme_value_dark"
        case .light: "settings_theme_value_light"
        default: "settings_theme_value_system"
        }
    }

}

@MainActor
private func settingsPreview(guest: Bool, languageTag: String) -> some View {
    SettingsNativeTab(
        state: IosSettingsTabState(
            showGuestCard: guest, showAddRows: true, city: guest ? nil : "Мінск", theme: guest ? .system : .dark,
            languageTag: languageTag, checkingUpdates: false, updateAvailable: false, updateChecksEnabled: true,
            version: "1.0", canRateApp: true, hasBusinesses: !guest, businessMode: false,
            notifications: IosNotificationSettingsState(
                guest: guest, checked: !guest, enabled: !guest, descriptionKey: "settings_notifications_description",
                failureKey: nil, canRetry: false
            ),
            newsletter: IosNewsletterSettingsState(available: !guest, generation: "preview",
                                                   status: .unsubscribed, revision: nil, busy: false, failureKey: nil)
        ),
        strings: SettingsNativeStrings(languageTag: languageTag), open: { _ in }, checkForUpdates: {},
        setPushEnabled: { _ in }, refreshNotifications: {}, switchAccount: {}
    )
}

#Preview("Settings light") {
    settingsPreview(guest: false, languageTag: "ru").preferredColorScheme(.light)
}

#Preview("Settings dark") {
    settingsPreview(guest: false, languageTag: "be").preferredColorScheme(.dark)
}

#Preview("Settings guest light") {
    settingsPreview(guest: true, languageTag: "ru").preferredColorScheme(.light)
}

#Preview("Settings guest dark") {
    settingsPreview(guest: true, languageTag: "be").preferredColorScheme(.dark)
}

private extension IosNewsletterSettingsState {
    var statusKey: String {
        switch status {
        case .subscribed: "settings_newsletter_active"
        case .pendingEmailVerification: "settings_newsletter_verify"
        case .pendingConfirmation, .unsubscribed: "settings_newsletter_inactive"
        default: failureKey == nil ? "notifications_loading" : "settings_newsletter_unavailable"
        }
    }
}

private struct SettingsNewsletterSheet: View {
    let state: IosNewsletterSettingsState
    let strings: SettingsNativeStrings
    let change: (Bool, String) -> Void
    let retry: () -> Void
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                HStack(alignment: .top) {
                    Text(strings.text("settings_newsletter_title"))
                        .font(CoffeePeekNativeStyle.font(24, weight: "Bold", relativeTo: .title2))
                        .accessibilityAddTraits(.isHeader)
                    Spacer(minLength: 8)
                    Button(strings.text("settings_newsletter_close"), systemImage: "xmark", action: { dismiss() })
                        .labelStyle(.iconOnly)
                        .foregroundStyle(CoffeePeekNativeStyle.foreground)
                        .frame(minWidth: 44, minHeight: 44)
                }
                Text(strings.text("settings_newsletter_intro"))
                    .foregroundStyle(CoffeePeekNativeStyle.secondary)
                if state.available { actions }
            }
            .padding(24)
        }
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
        .settingsAppearance()
    }

    @ViewBuilder private var actions: some View {
        if let failure = state.failureKey {
            Text(strings.text(failure)).font(.footnote).foregroundStyle(.secondary)
        }
        if state.busy {
            ProgressView().accessibilityLabel(strings.text("notifications_loading"))
        } else if let status = state.status, let revision = state.revision {
            switch status {
            case .pendingConfirmation, .unsubscribed:
                subscribeButton(revision: revision)
                Text(strings.text("settings_newsletter_confirmation_help")).font(.footnote).foregroundStyle(.secondary)
                if status == .pendingConfirmation { declineLink(revision: revision) }
            case .pendingEmailVerification:
                Text(strings.text("settings_newsletter_verification_help")).foregroundStyle(.secondary)
                Button(strings.text("notifications_retry_settings"), action: retry)
                declineLink(revision: revision)
            case .subscribed:
                Text(strings.text("settings_newsletter_active"))
                Button(strings.text("settings_newsletter_unsubscribe")) { change(false, revision) }
                    .foregroundStyle(CoffeePeekNativeStyle.foreground)
                    .padding(.vertical, 8)
            default:
                Button(strings.text("notifications_retry_settings"), action: retry)
            }
        } else {
            Button(strings.text("notifications_retry_settings"), action: retry)
        }
    }

    private func subscribeButton(revision: String) -> some View {
        Button {
            change(true, revision)
        } label: {
            Text(strings.text("settings_newsletter_subscribe"))
                .font(CoffeePeekNativeStyle.font(17, weight: "Bold"))
                .foregroundStyle(.black)
                .frame(maxWidth: .infinity, minHeight: 52)
                .background(CoffeePeekNativeStyle.color(0xFACC15), in: RoundedRectangle(cornerRadius: 12))
        }
        .buttonStyle(.plain)
    }

    private func declineLink(revision: String) -> some View {
        Button(strings.text("settings_newsletter_decline")) { change(false, revision) }
            .foregroundStyle(CoffeePeekNativeStyle.foreground)
            .padding(.vertical, 8)
    }
}
