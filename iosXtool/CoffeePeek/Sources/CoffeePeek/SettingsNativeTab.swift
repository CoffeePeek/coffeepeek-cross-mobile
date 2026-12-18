import ComposeApp
import SwiftUI
import VisionKit

struct SettingsNativeTab: View {
    let state: IosSettingsTabState
    let strings: SettingsNativeStrings
    let open: (IosSettingsAction) -> Void
    let checkForUpdates: () -> Void
    let setPushEnabled: (Bool) -> Void
    let refreshNotifications: () -> Void
    let switchAccount: () -> Void
    @State private var loyaltyRegister: IosLoyaltyRegister?
    @State private var loyaltyPoints: [IosLoyaltyPoint] = []
    @State private var showLoyaltyRegister = false
    var headerTopInset: CGFloat = 0

    var body: some View {
        ScrollView {
            content
                .padding(.horizontal, 16)
                .padding(.bottom, 100)
        }
        .ignoresSafeArea(.container, edges: .top)
        .settingsAppearance()
        .task(id: state.showGuestCard) {
            loyaltyPoints = []
            loyaltyRegister = nil
            guard !state.showGuestCard,
                  let register = try? await IosLoyaltyWalletKt.openIosLoyaltyRegister(),
                  let points = try? await register.points(),
                  !points.isEmpty, !Task.isCancelled else { return }
            loyaltyRegister = register
            loyaltyPoints = points
        }
        .onChange(of: state.showGuestCard) { _, guest in
            if guest { showLoyaltyRegister = false }
        }
        .sheet(isPresented: $showLoyaltyRegister) {
            if let register = loyaltyRegister {
                LoyaltyNativeRegister(register: register, points: loyaltyPoints, strings: strings)
            }
        }
    }

    private var content: some View {
        VStack(alignment: .leading, spacing: 16) {
            CoffeePeekNativeRootHeader(title: strings.text("settings_tab_title")) { EmptyView() }
                .padding(.top, headerTopInset)
            if state.showGuestCard { guestSection }
            if state.hasBusinesses { businessSection }
            if !loyaltyPoints.isEmpty {
                SettingsNativeStyle.section(strings.text("loyalty_register")) {
                    SettingsNativeRow(title: strings.text("loyalty_guest_order"), systemImage: "qrcode", navigates: true) {
                        showLoyaltyRegister = true
                    }
                }
            }
            if state.showAddRows { addSection }
            preferencesSection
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
        SettingsNativeStyle.section(strings.text("settings_section_settings")) {
            SettingsNativeRow(
                title: strings.text("settings_city_row"), description: strings.text("settings_city_row_description"),
                systemImage: "location", value: state.city ?? strings.text("settings_city_not_selected"), navigates: true
            ) { open(.city) }
            SettingsNativeStyle.divider
            SettingsNativeRow(
                title: strings.text("settings_theme_row"), description: strings.text("settings_theme_row_description"),
                systemImage: "theme", value: strings.text(themeValue), navigates: true
            ) { open(.theme) }
            SettingsNativeStyle.divider
            SettingsNativeRow(
                title: strings.text("settings_language_title"), description: strings.text("settings_language_row_description"),
                systemImage: "globe", value: strings.text(languageValue), navigates: true
            ) { open(.language) }
            SettingsNativeStyle.divider
            notificationRows
        }
    }

    @ViewBuilder
    private var notificationRows: some View {
        let preference = state.notifications
        let title = strings.text("settings_notifications_title")
        let description = strings.text(preference.descriptionKey)
        if preference.guest {
            SettingsNativeRow(title: title, description: description, systemImage: "bell", navigates: true) { open(.login) }
        } else {
            SettingsNativeLabel.toggle(title, description: description, icon: "bell",
                                       isOn: Binding(get: { preference.checked }, set: { setPushEnabled($0) }))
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
        SettingsNativeStyle.section(strings.text("settings_section_other"),
                                    description: strings.text("settings_section_other_description")) {
            SettingsNativeRow(
                title: strings.text("settings_support"), description: strings.text("settings_support_description"),
                systemImage: "text.bubble", navigates: true
            ) { open(.support) }
            SettingsNativeStyle.divider
            SettingsNativeRow(
                title: strings.text("settings_policy_row"), systemImage: "lock.shield", navigates: true
            ) { open(.usage) }
            SettingsNativeStyle.divider
            SettingsNativeRow(title: strings.text("settings_share"), systemImage: "square.and.arrow.up") { open(.share) }
            if state.canRateApp {
                SettingsNativeStyle.divider
                SettingsNativeRow(title: strings.text("settings_rate_app"), systemImage: "star") { open(.rate) }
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
        switch state.languageTag {
        case "be": "settings_language_belarusian"
        case "ru": "settings_language_russian"
        default: "settings_language_english"
        }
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
            showGuestCard: guest, showAddRows: true, city: guest ? nil : "Minsk", theme: guest ? .system : .dark,
            languageTag: languageTag, checkingUpdates: false, updateAvailable: false, updateChecksEnabled: true,
            version: "1.0", canRateApp: true, hasBusinesses: !guest, businessMode: false,
            notifications: IosNotificationSettingsState(
                guest: guest, checked: !guest, enabled: !guest, descriptionKey: "settings_notifications_description",
                failureKey: nil, canRetry: false
            )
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

private struct LoyaltyNativeRegister: View {
    let register: IosLoyaltyRegister
    let points: [IosLoyaltyPoint]
    let strings: SettingsNativeStrings
    @Environment(\.dismiss) private var dismiss
    @State private var point = ""
    @State private var drinks: [IosLoyaltyOrderDrink] = []
    @State private var drink = ""
    @State private var quantity = 1
    @State private var scanner = false
    @State private var credited = false
    @State private var order: IosLoyaltyOrderState?
    @State private var busy = true
    @State private var failed = false

    var body: some View {
        NavigationStack {
            List {
                if canStart {
                    Picker(strings.text("loyalty_point"), selection: $point) {
                        ForEach(points, id: \.id) { point in Text(point.name.isEmpty ? strings.text("loyalty_point") : point.name).tag(point.id) }
                    }
                    .onChange(of: point) { _, _ in drinks = []; drink = ""; credited = false }
                    if DataScannerViewController.isSupported && DataScannerViewController.isAvailable {
                        Button(strings.text("loyalty_scan"), systemImage: "qrcode.viewfinder") { scanner = true }
                    } else { Text(strings.text("loyalty_camera_unavailable")) }
                    if credited { Label(strings.text("loyalty_checkin_success"), systemImage: "checkmark.circle") }
                    if !drinks.isEmpty {
                        Picker(strings.text("loyalty_drink"), selection: $drink) {
                            ForEach(drinks, id: \.id) { Text($0.name).tag($0.id) }
                        }
                        Stepper("\(quantity)", value: $quantity, in: 1...20)
                        Button(strings.text("loyalty_quote")) {
                            Task { await run { try await register.quote(drinkId: drink, quantity: Int32(quantity)) } }
                        }
                    }
                }
                if let order, !canStart {
                    orderControls(order)
                }
                if busy { ProgressView() }
                if failed { Text(strings.text("loyalty_retry")).foregroundStyle(.secondary) }
                if order == nil && !busy {
                    Button(strings.text("loyalty_check_order")) { Task { await run { try await register.reconcile() } } }
                }
            }
            .navigationTitle(strings.text("loyalty_register"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .cancellationAction) {
                Button { dismiss() } label: { Label(strings.text("settings_tab_title"), systemImage: "xmark") }.labelStyle(.iconOnly)
            } }
            .task {
                point = points.first?.id ?? ""
                busy = false
                await run { try await register.reconcile() }
            }
            .sheet(isPresented: $scanner) {
                LoyaltyCameraScanner { token in
                    guard scanner else { return }
                    scanner = false
                    Task { await scanned(token) }
                }
            }
        }
    }

    private var canStart: Bool {
        !busy && (order?.status == "RequiresQuote" || order?.status == "QuoteRejected" || order?.status == "InvalidBasket")
    }

    @ViewBuilder private func orderControls(_ state: IosLoyaltyOrderState) -> some View {
        if let progress = state.stampsAfter {
            LabeledContent(strings.text("loyalty_progress"), value: progress.stringValue)
        }
        if state.freeDrinkCount > 0 {
            LabeledContent(strings.text("loyalty_free"), value: String(state.freeDrinkCount))
        }
        if state.orderState == "Committed" { Label(strings.text("loyalty_committed"), systemImage: "checkmark.circle") }
        if state.canConfirm {
            Button(strings.text("loyalty_paid")) { Task { await run { try await register.confirmPayment() } } }.disabled(busy)
        }
        if state.canCancel {
            Button(strings.text("loyalty_cancel_order")) { Task { await run { try await register.cancelUnpaid() } } }.disabled(busy)
        }
        if state.status == "QuoteUncertain" {
            Button(strings.text("loyalty_check_order")) { Task { await run { try await register.retryQuote() } } }.disabled(busy)
        } else if let id = state.orderId, state.canAcknowledge {
            Button(strings.text("loyalty_next_guest")) {
                Task {
                    drinks = []; drink = ""; quantity = 1
                    await run {
                        _ = try await register.acknowledge(orderId: id)
                        return try await register.reconcile()
                    }
                }
            }.disabled(busy)
        } else {
            Button(strings.text("loyalty_check_order")) { Task { await run { try await register.reconcile() } } }.disabled(busy)
        }
    }

    private func scanned(_ token: String) async {
        guard !busy else { return }
        busy = true
        defer { busy = false }
        credited = false
        if token.hasPrefix("CPCHK1:") {
            drinks = []
            drink = ""
            guard let shopId = points.first(where: { $0.id == point })?.shopId else { failed = true; return }
            let result = try? await register.scanCheckIn(shopId: shopId, token: token)
            credited = result?.status == "credited"
            failed = !credited
            return
        }
        drinks = (try? await register.scan(token: token, pointId: point)) ?? []
        drink = drinks.first(where: { $0.rewardEligible })?.id ?? drinks.first?.id ?? ""
        quantity = 1
        failed = drinks.isEmpty
    }

    private func run(_ operation: () async throws -> IosLoyaltyOrderState?) async {
        guard !busy else { return }
        busy = true
        defer { busy = false }
        if let result = try? await operation() {
            order = result
            failed = false
        } else {
            order = nil
            failed = true
        }
    }
}

private struct LoyaltyCameraScanner: UIViewControllerRepresentable {
    let receive: (String) -> Void

    func makeCoordinator() -> Coordinator { Coordinator(receive: receive) }

    func makeUIViewController(context: Context) -> DataScannerViewController {
        let scanner = DataScannerViewController(recognizedDataTypes: [.barcode(symbologies: [.qr])],
                                               qualityLevel: .balanced, recognizesMultipleItems: false,
                                               isHighlightingEnabled: true)
        scanner.delegate = context.coordinator
        try? scanner.startScanning()
        return scanner
    }

    func updateUIViewController(_ controller: DataScannerViewController, context: Context) {}

    static func dismantleUIViewController(_ scanner: DataScannerViewController, coordinator: Coordinator) {
        scanner.stopScanning()
    }

    final class Coordinator: NSObject, DataScannerViewControllerDelegate {
        private let receive: (String) -> Void
        init(receive: @escaping (String) -> Void) { self.receive = receive }

        func dataScanner(_ scanner: DataScannerViewController, didAdd addedItems: [RecognizedItem], allItems: [RecognizedItem]) {
            for item in addedItems {
                guard case let .barcode(barcode) = item, let token = barcode.payloadStringValue,
                      (token.utf8.count == 64 || (token.hasPrefix("CPCHK1:") && token.utf8.count == 71)),
                      token.utf8.suffix(64).allSatisfy({
                          (48...57).contains($0) || (65...70).contains($0) || (97...102).contains($0)
                      }) else { continue }
                scanner.stopScanning()
                receive(token)
                return
            }
        }
    }
}
