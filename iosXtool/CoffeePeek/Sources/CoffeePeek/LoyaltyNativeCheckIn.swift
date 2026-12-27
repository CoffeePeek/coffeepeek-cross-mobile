import ComposeApp
import SwiftUI

extension CheckInNativeStrings {
    static func loyalty(_ languageTag: String) -> CheckInNativeStrings {
        CheckInNativeStrings(languageTag: languageTag, table: "NativeLoyalty")
    }
    func text(_ text: IosLoyaltyText) -> String {
        String(format: self[text.key].replacingOccurrences(of: "$s", with: "$@"),
               locale: Locale(identifier: languageTag), arguments: text.arguments.map { $0 as NSString })
    }
}

/// Lives with the check-in form, so a scan that opened the app is handled before anything is drawn.
@MainActor
final class LoyaltyNativeVisitModel: ObservableObject {
    let visit: IosLoyaltyVisit
    @Published private(set) var state: IosLoyaltyVisitState
    private var observation: IosLoyaltyObservation?

    init(_ visit: IosLoyaltyVisit) {
        self.visit = visit
        state = visit.current()
        observation = visit.observe { [weak self] in self?.state = $0 }
    }

    isolated deinit { observation?.cancel() }

    var actions: LoyaltyNativeCardActions {
        LoyaltyNativeCardActions(chooseDrink: visit.chooseDrink, confirm: visit.confirm, retry: visit.retry)
    }
}

struct LoyaltyNativeCardActions {
    var chooseDrink: (String) -> Void = { _ in }
    var confirm: () -> Void = {}
    var retry: () -> Void = {}
}

/// Draws nothing while the café is not known to have a program.
struct LoyaltyNativeCheckIn: View {
    @ObservedObject var model: LoyaltyNativeVisitModel
    let languageTag: String
    @State private var scanning = false

    var body: some View {
        if model.state.visible {
            LoyaltyNativeCard(state: model.state, strings: .loyalty(languageTag), actions: model.actions,
                              clock: { model.visit.clock() }, scan: { scanning = true })
                .fullScreenCover(isPresented: $scanning) {
                    LoyaltyNativeScanner(strings: .loyalty(languageTag), close: { scanning = false }) { text in
                        guard scanning else { return }
                        scanning = false
                        model.visit.scanned(text: text)
                    }
                }
        }
    }
}

private struct LoyaltyNativeCard: View {
    let state: IosLoyaltyVisitState
    let strings: CheckInNativeStrings
    let actions: LoyaltyNativeCardActions
    let clock: () -> String
    let scan: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            if let receipt = state.receipt {
                LoyaltyNativeReceipt(receipt: receipt, strings: strings, clock: clock)
            } else if state.checking {
                CoffeePeekNativeLoader(label: strings["loyalty_checking"], size: 32, showsLabel: true).frame(maxWidth: .infinity)
            } else {
                offer
                problem
                if state.canRetry {
                    CoffeePeekNativeActionButton(title: strings["loyalty_retry"], busy: state.confirming, action: actions.retry)
                } else if let label = state.scan {
                    CoffeePeekNativeActionButton(title: strings.text(label), symbol: "qrcode.viewfinder", action: scan)
                }
            }
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(CoffeePeekNativeStyle.surface, in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusBlock))
    }

    @ViewBuilder private var offer: some View {
        if let title = state.title {
            Text(strings.text(title)).font(CoffeePeekNativeStyle.font(.title3)).accessibilityAddTraits(.isHeader)
            LoyaltyNativeProgress(stamps: Int(state.stamps), size: Int(state.roundSize), strings: strings)
        }
        if let explanation = state.explanation { Text(strings.text(explanation)).fixedSize(horizontal: false, vertical: true) }
        if !state.drinks.isEmpty { drinks }
        if let claim = state.claim {
            CoffeePeekNativeActionButton(title: strings.text(claim), busy: state.confirming, enabled: state.canConfirm, action: actions.confirm)
        }
    }

    private var drinks: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(strings["loyalty_drink"]).font(CoffeePeekNativeStyle.font(.caption)).foregroundStyle(CoffeePeekNativeStyle.secondary)
            Picker(strings["loyalty_drink"], selection: Binding(get: { state.selectedDrinkId ?? "" }, set: actions.chooseDrink)) {
                if state.selectedDrinkId == nil { Text(strings["loyalty_drink_choose"]).tag("") }
                ForEach(state.drinks, id: \.id) { Text($0.title).tag($0.id) }
            }
            .pickerStyle(.menu).labelsHidden().frame(minHeight: 44)
            .disabled(!state.canChooseDrink)
        }
    }

    @ViewBuilder private var problem: some View {
        if let problem = state.problem {
            Text(strings.text(problem)).foregroundStyle(CoffeePeekNativeStyle.error).fixedSize(horizontal: false, vertical: true)
        }
    }
}

/// What the guest shows to the barista. The seconds run, so a screenshot is easy to tell apart.
private struct LoyaltyNativeReceipt: View {
    let receipt: IosLoyaltyReceipt
    let strings: CheckInNativeStrings
    let clock: () -> String

    var body: some View {
        VStack(spacing: 12) {
            VStack(spacing: 4) {
                Text(strings.text(receipt.title)).font(CoffeePeekNativeStyle.font(.title1))
                Text(receipt.drink).font(CoffeePeekNativeStyle.font(.headline))
                if let next = receipt.next { Text(strings.text(next)).foregroundStyle(CoffeePeekNativeStyle.secondaryAccent) }
            }
            .accessibilityElement(children: .combine)
            LoyaltyNativeProgress(stamps: Int(receipt.stamps), size: Int(receipt.roundSize), strings: strings)
            TimelineView(.periodic(from: .now, by: 0.5)) { _ in
                Text(clock()).font(CoffeePeekNativeStyle.font(.title2)).monospacedDigit()
                    .foregroundStyle(CoffeePeekNativeStyle.secondaryAccent)
            }
            .accessibilityHidden(true)
            Text(strings["loyalty_show_barista"]).font(CoffeePeekNativeStyle.font(.headline))
            Text(strings.text(receipt.hint)).font(CoffeePeekNativeStyle.font(.caption)).foregroundStyle(CoffeePeekNativeStyle.secondary)
        }
        .multilineTextAlignment(.center)
        .frame(maxWidth: .infinity)
        .onAppear { UIAccessibility.post(notification: .announcement, argument: strings.text(receipt.title)) }
    }
}

/// One circle per drink of the round; the last one is the treat.
private struct LoyaltyNativeProgress: View {
    let stamps: Int
    let size: Int
    let strings: CheckInNativeStrings

    var body: some View {
        if size > 0 {
            LazyVGrid(columns: [GridItem(.adaptive(minimum: 28, maximum: 28), spacing: 4)], alignment: .leading, spacing: 4) {
                ForEach(0..<size, id: \.self) { stamp(filled: $0 < stamps, treat: $0 == size - 1) }
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(strings.format("loyalty_progress_description", String(stamps), String(size)))
        }
    }

    private func stamp(filled: Bool, treat: Bool) -> some View {
        Circle().fill(filled ? CoffeePeekNativeStyle.accent : CoffeePeekNativeStyle.surface)
            .overlay { Circle().strokeBorder(filled || treat ? CoffeePeekNativeStyle.accent : CoffeePeekNativeStyle.border) }
            .overlay {
                if filled || treat {
                    Image(systemName: treat ? "star.fill" : "checkmark").font(.system(size: 12, weight: .semibold))
                        .foregroundStyle(filled ? CoffeePeekNativeStyle.onAccent : CoffeePeekNativeStyle.secondaryAccent)
                }
            }
            .frame(width: 28, height: 28)
    }
}

private func loyaltyPreviewState(receipt: Bool = false) -> IosLoyaltyVisitState {
    IosLoyaltyVisitState(visible: true, checking: false, title: IosLoyaltyText(key: "loyalty_progress", arguments: ["3", "7"]),
        stamps: 3, roundSize: 7, explanation: nil, drinks: [IosLoyaltyChoice(id: "latte", title: "Латте")], selectedDrinkId: "latte",
        canChooseDrink: true, claim: IosLoyaltyText(key: "loyalty_get_stamp", arguments: []), canConfirm: true, confirming: false,
        problem: nil, scan: nil, canRetry: false,
        receipt: receipt ? IosLoyaltyReceipt(id: "visit", title: IosLoyaltyText(key: "loyalty_received_stamp", arguments: ["4", "7"]),
            drink: "Латте", next: nil, stamps: 4, roundSize: 7, hint: IosLoyaltyText(key: "loyalty_receipt_hint", arguments: [])) : nil)
}

@MainActor
private func loyaltyCardPreview() -> some View {
    VStack(spacing: 16) {
        LoyaltyNativeCard(state: loyaltyPreviewState(), strings: .loyalty("ru"), actions: LoyaltyNativeCardActions(), clock: { "14:05:09" }, scan: {})
        LoyaltyNativeCard(state: loyaltyPreviewState(receipt: true), strings: .loyalty("ru"), actions: LoyaltyNativeCardActions(), clock: { "14:05:09" }, scan: {})
    }.padding().foregroundStyle(CoffeePeekNativeStyle.foreground).background(CoffeePeekNativeStyle.background)
}
#Preview("Loyalty card light") { loyaltyCardPreview().preferredColorScheme(.light) }
#Preview("Loyalty card dark") { loyaltyCardPreview().preferredColorScheme(.dark) }
