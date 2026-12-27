import ComposeApp
import SwiftUI

/// Invitations and the café QR; shared code follows the signed-in account.
@MainActor
final class LoyaltyNativeWorkModel: ObservableObject {
    private let work = IosLoyaltyWorkKt.openIosLoyaltyWork()
    @Published private(set) var state: IosLoyaltyWorkState
    @Published var qr: LoyaltyNativeQrModel?
    private var observation: IosLoyaltyObservation?

    init() {
        state = work.current()
        observation = work.observe { [weak self] state in
            self?.state = state
            if !state.canShowQr { self?.qr = nil }
        }
    }

    isolated deinit {
        observation?.cancel()
        work.close()
    }

    func refresh() { work.refresh() }
    func answer(_ id: String, accept: Bool) { work.answer(invitationId: id, accept: accept) }
    func showQr() { qr = work.openQr().map(LoyaltyNativeQrModel.init) }
}

extension View {
    /// Keeps the access fresh while the screen is visible and presents the QR over everything.
    func loyaltyNativeQr(_ model: LoyaltyNativeWorkModel, languageTag: String) -> some View {
        modifier(LoyaltyNativeQrPresentation(model: model, languageTag: languageTag))
    }
}

private struct LoyaltyNativeQrPresentation: ViewModifier {
    @ObservedObject var model: LoyaltyNativeWorkModel
    let languageTag: String
    @Environment(\.scenePhase) private var scenePhase

    func body(content: Content) -> some View {
        content
            .onAppear(perform: model.refresh)
            .onChange(of: scenePhase) { _, phase in if phase == .active { model.refresh() } }
            .fullScreenCover(item: $model.qr) { qr in
                LoyaltyNativeQrScreen(model: qr, strings: .loyalty(languageTag), close: { model.qr = nil })
            }
    }
}

/// Settings: a barista has no business tab, so invitations and the QR live here. Hidden from everyone else.
struct LoyaltyNativeWorkSection: View {
    @ObservedObject var model: LoyaltyNativeWorkModel
    let languageTag: String

    var body: some View {
        LoyaltyNativeWorkRows(state: model.state, strings: .loyalty(languageTag), answer: model.answer, showQr: model.showQr)
    }
}

private struct LoyaltyNativeWorkRows: View {
    let state: IosLoyaltyWorkState
    let strings: CheckInNativeStrings
    let answer: (String, Bool) -> Void
    let showQr: () -> Void

    var body: some View {
        if state.worksAsBarista || !state.invitations.isEmpty || state.problem != nil {
            SettingsNativeStyle.section(strings["loyalty_work"]) {
                ForEach(state.invitations, id: \.id) { invitation($0) }
                if let problem = state.problem {
                    Text(strings.text(problem)).foregroundStyle(CoffeePeekNativeStyle.error)
                        .frame(maxWidth: .infinity, alignment: .leading).padding(16)
                }
                if state.worksAsBarista {
                    SettingsNativeRow(title: strings["loyalty_show_qr"], description: strings["loyalty_show_qr_hint"],
                                      systemImage: "qrcode", navigates: true, action: showQr)
                }
            }
        }
    }

    private func invitation(_ invitation: IosLoyaltyChoice) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(strings.format("loyalty_invitation", invitation.title)).fixedSize(horizontal: false, vertical: true)
            HStack(spacing: 8) {
                CoffeePeekNativeActionButton(title: strings["loyalty_accept"], enabled: !state.answering) { answer(invitation.id, true) }
                Button(strings["loyalty_decline"]) { answer(invitation.id, false) }
                    .frame(minHeight: 44).padding(.horizontal, 8).disabled(state.answering)
            }
        }.padding(16)
    }
}

/// Business tab: the owner's button above the cafés.
struct LoyaltyNativeOwnerButton: View {
    @ObservedObject var model: LoyaltyNativeWorkModel
    let languageTag: String

    var body: some View {
        if model.state.canShowQr {
            CoffeePeekNativeActionButton(title: CheckInNativeStrings.loyalty(languageTag)["loyalty_show_qr"], symbol: "qrcode", action: model.showQr)
        }
    }
}

@MainActor
private func loyaltyWorkPreview() -> some View {
    LoyaltyNativeWorkRows(state: IosLoyaltyWorkState(invitations: [IosLoyaltyChoice(id: "i", title: "Why Knot?")], answering: false,
        worksAsBarista: true, canShowQr: true, problem: nil), strings: .loyalty("ru"), answer: { _, _ in }, showQr: {})
        .padding().foregroundStyle(CoffeePeekNativeStyle.foreground).background(CoffeePeekNativeStyle.background)
}
#Preview("Loyalty work light") { loyaltyWorkPreview().preferredColorScheme(.light) }
#Preview("Loyalty work dark") { loyaltyWorkPreview().preferredColorScheme(.dark) }
