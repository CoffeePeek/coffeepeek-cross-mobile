#if DEBUG && COFFEEPEEK_LOYALTY_PREVIEW && targetEnvironment(simulator)
import SwiftUI

/// Separate simulator root, never a fallback for an authenticated work session.
struct LoyaltyStaffPreviewScreen: View {
    private typealias Order = LoyaltyStaffPreviewOrder
    private typealias Style = CoffeePeekNativeStyle
    @AppStorage("coffeepeek.staff.preview.v1") private var checkpoint = Data()
    @State private var loseResponse = false
    @State private var confirming: UUID?
    @Environment(\.locale) private var locale

    private var order: Order {
        (try? JSONDecoder().decode(Order.self, from: checkpoint)) ?? Order()
    }

    private func change(_ update: (inout Order) -> Void) {
        var current = order
        update(&current)
        if let data = try? JSONEncoder().encode(current) { checkpoint = data }
    }

    private func copy(_ key: String) -> String {
        let code = locale.language.languageCode?.identifier ?? "en"
        let language = code == "ru" || code == "be" ? code : "en"
        let bundle = Bundle.main.url(forResource: language, withExtension: "lproj").flatMap { Bundle(url: $0) }
        return (bundle ?? .main).localizedString(forKey: key, value: nil, table: "LoyaltyStaffPreview")
    }

    var body: some View {
        let current = order
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                Label(copy("sandbox"), systemImage: "testtube.2")
                    .font(Style.font(.callout, weight: "SemiBold")).foregroundStyle(Style.secondaryAccent)
                Text(copy("title")).font(Style.rootHeadingFont).accessibilityAddTraits(.isHeader)
                if let receipt = current.visibleOrder {
                    summary(receipt, unknown: current.needsLookup)
                } else if let basket = current.basket {
                    editor(basket)
                } else {
                    start(current.point)
                }
            }
            .padding(20)
            .frame(maxWidth: 560, alignment: .leading)
        }
        .settingsAppearance()
        .alert(copy("question"), isPresented: Binding(
            get: { confirming != nil }, set: { if !$0 { confirming = nil } }
        ), presenting: confirming) { id in
            Button(copy("confirm")) { change { $0.confirmPaid(id, loseResponse: loseResponse) } }
            Button(copy("back"), role: .cancel) {}
        } message: { _ in
            Text(copy("warning"))
        }
    }

    @ViewBuilder private func start(_ point: Order.Point?) -> some View {
        SettingsNativeStyle.section(copy("assigned")) {
            ForEach(Order.Point.allCases, id: \.self) { option in
                Button {
                    change { $0.choose(option) }
                } label: {
                    HStack {
                        Image(systemName: "mappin.and.ellipse")
                        Text(copy(option.rawValue))
                        Spacer()
                        if option == point {
                            Image(systemName: "checkmark.circle.fill").foregroundStyle(Style.secondaryAccent)
                        }
                    }
                    .padding(16).contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(option == point ? .isSelected : [])
                if option == .centre { SettingsNativeStyle.divider }
            }
        }
        if let point {
            SettingsNativeStyle.heading(copy("testQR"), description: copy("guest"))
            CoffeePeekNativeActionButton(title: copy("accrual"), symbol: "qrcode") {
                change { $0.scanFixture(.accrual) }
            }
            CoffeePeekNativeActionButton(title: copy("redeem"), primary: false, symbol: "ticket") {
                change { $0.scanFixture(.redeem) }
            }
            detail(copy(point == .east ? "discount" : "gift"))
        }
    }

    @ViewBuilder private func editor(_ draft: Order.Basket) -> some View {
        SettingsNativeStyle.heading(copy(draft.point.rawValue), description: copy("guest"))
        VStack(alignment: .leading, spacing: 16) {
            Stepper(value: Binding(
                get: { draft.cups },
                set: { count in change { $0.edit { $0.setCups(count) } } }
            ), in: 1...5) {
                Text("\(copy("drink")) × \(draft.cups)").font(CoffeePeekNativeStyle.font(.headline))
            }
            SettingsNativeStyle.divider
            if draft.isRedeeming {
                Label(copy(draft.discounted ? "discount" : "gift"), systemImage: "ticket")
            } else if draft.canApplyEarned {
                Toggle(copy("apply"), isOn: Binding(
                    get: { draft.applyEarned },
                    set: { apply in change { $0.edit { $0.useEarned(apply) } } }
                ))
            } else {
                detail(copy("hint"))
            }
        }.padding(16).settingsCard()
        CoffeePeekNativeActionButton(title: copy("quote")) { change { $0.quote() } }
        CoffeePeekNativeActionButton(title: copy("rescan"), primary: false) { change { $0.choose(draft.point) } }
    }

    @ViewBuilder private func summary(_ receipt: Order.Reservation, unknown: Bool) -> some View {
        let basket = receipt.basket
        let status = unknown ? "unknown" : receipt.result.rawValue
        SettingsNativeStyle.heading(copy(status), description: copy(basket.point.rawValue))
        Text(receipt.id.uuidString).font(.footnote.monospaced()).textSelection(.enabled)
        if unknown {
            detail(copy("lookupHint"))
            CoffeePeekNativeActionButton(title: copy("lookup"), symbol: "arrow.clockwise") {
                change { $0.reconcile(receipt.id) }
            }
        } else if receipt.result == .reserved {
            reservation(receipt)
        } else if receipt.result == .review {
            detail(copy("reviewHint"))
            CoffeePeekNativeActionButton(title: copy("reset"), primary: false) {
                loseResponse = false
                checkpoint = Data()
            }
        } else {
            if receipt.result == .committed { ticket(basket) } else { detail(copy("unchanged")) }
            CoffeePeekNativeActionButton(title: copy("next")) {
                loseResponse = false
                change { $0.nextGuest() }
            }
        }
    }

    private func ticket(_ basket: Order.Basket) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            LabeledContent(copy("drink"), value: "\(basket.cups)")
            if basket.isRedeeming || basket.applyEarned {
                Label(copy(basket.discounted ? "discount" : "gift"), systemImage: "ticket")
            }
            LabeledContent(copy("paidCount"), value: "\(basket.paid)")
            SettingsNativeStyle.divider
            LabeledContent(copy("stamps"), value: "\(basket.finalStamps) / 5")
            LabeledContent(copy("coupons"), value: "\(basket.finalCoupons)")
            ProgressView(value: Double(basket.finalStamps), total: 5)
                .accessibilityHidden(true)
        }.padding(16).settingsCard()
    }

    private func reservation(_ receipt: Order.Reservation) -> some View {
        TimelineView(.periodic(from: .now, by: 1)) { context in
            let remaining = Int(ceil(receipt.expires.timeIntervalSince(context.date)))
            VStack(alignment: .leading, spacing: 14) {
                if remaining > 0 {
                    ticket(receipt.basket)
                    let time = String(format: "%d:%02d", remaining / 60, remaining % 60)
                    Label("\(copy("hold")) \(time)", systemImage: "timer").monospacedDigit()
                    Toggle(copy("lost"), isOn: $loseResponse)
                    Button(copy("expire")) { change { $0.simulateExpiry(receipt.id) } }
                        .foregroundStyle(Style.secondaryAccent).frame(minHeight: 44)
                    CoffeePeekNativeActionButton(title: copy(receipt.basket.paid > 0 ? "payment" : "handed")) {
                        confirming = receipt.id
                    }
                } else {
                    detail(copy("expired"))
                    CoffeePeekNativeActionButton(title: copy("alreadyPaid")) { confirming = receipt.id }
                }
                CoffeePeekNativeActionButton(title: copy("cancel"), primary: false) {
                    change { $0.cancelUnpaid(receipt.id) }
                }
            }
        }
    }

    private func detail(_ value: String) -> some View {
        Text(value).font(CoffeePeekNativeStyle.font(.callout)).foregroundStyle(Style.secondary).fixedSize(horizontal: false, vertical: true)
    }
}
#endif
