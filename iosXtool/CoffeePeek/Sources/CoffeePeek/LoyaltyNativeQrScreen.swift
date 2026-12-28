import ComposeApp
import CoreImage
import SwiftUI

@MainActor
final class LoyaltyNativeQrModel: ObservableObject, Identifiable {
    private let qr: IosLoyaltyShopQr
    @Published private(set) var state: IosLoyaltyShopQrState
    private var observation: IosLoyaltyObservation?

    init(_ qr: IosLoyaltyShopQr) {
        self.qr = qr
        state = qr.current()
        observation = qr.observe { [weak self] in self?.state = $0 }
    }

    isolated deinit {
        observation?.cancel()
        qr.close()
    }

    func shown() { qr.shown() }
    func hidden() { qr.hidden() }
    func choose(_ id: String) { qr.choose(shopId: id) }
}

/// The barista holds this up to a guest. Codes are requested only while it is on screen.
struct LoyaltyNativeQrScreen: View {
    @ObservedObject var model: LoyaltyNativeQrModel
    let strings: CheckInNativeStrings
    let close: () -> Void
    @Environment(\.scenePhase) private var scenePhase

    var body: some View {
        LoyaltyNativeQrContent(state: model.state, strings: strings, choose: model.choose, close: close)
            .onAppear { visible(true) }
            .onDisappear { visible(false) }
            .onChange(of: scenePhase) { old, phase in
                if phase == .background { visible(false) } else if phase == .active, old != .active { visible(true) }
            }
    }

    private func visible(_ shown: Bool) {
        UIApplication.shared.isIdleTimerDisabled = shown
        if shown { model.shown() } else { model.hidden() }
    }
}

private struct LoyaltyNativeQrContent: View {
    let state: IosLoyaltyShopQrState
    let strings: CheckInNativeStrings
    let choose: (String) -> Void
    let close: () -> Void
    @State private var image: UIImage?

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 16) {
                    if state.shops.count > 1 { shops }
                    code
                    Text(strings.text(state.status)).multilineTextAlignment(.center)
                        .foregroundStyle(state.failed ? CoffeePeekNativeStyle.error : CoffeePeekNativeStyle.secondary)
                    ForEach(Array(state.visits.enumerated()), id: \.element.id) { index, visit in result(visit, latest: index == 0) }
                }.padding(16)
            }
            .background(CoffeePeekNativeStyle.background.ignoresSafeArea())
            .navigationTitle(state.shopName)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(strings["loyalty_close"], systemImage: "xmark", action: close).labelStyle(.iconOnly)
                }
            }
        }
        .font(CoffeePeekNativeStyle.font(.body))
        .foregroundStyle(CoffeePeekNativeStyle.foreground).tint(CoffeePeekNativeStyle.accent)
        .onChange(of: state.url, initial: true) { _, url in image = url.flatMap(printableCheckInQr) }
        .onChange(of: state.visits.first?.id) { _, id in
            if id != nil, let visit = state.visits.first {
                UIAccessibility.post(notification: .announcement, argument: strings.text(visit.title))
            }
        }
    }

    private var shops: some View {
        Picker(strings["loyalty_shop"], selection: Binding(get: { state.selectedShopId ?? "" }, set: choose)) {
            ForEach(state.shops, id: \.id) { Text($0.title).tag($0.id) }
        }.pickerStyle(.menu).frame(minHeight: 44)
    }

    @ViewBuilder private var code: some View {
        Group {
            if state.url != nil, let image {
                Image(uiImage: image).interpolation(.none).resizable().scaledToFit()
                    .accessibilityLabel(strings.format("loyalty_qr_description", state.shopName))
            } else {
                RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusBlock).fill(CoffeePeekNativeStyle.surface)
                    .overlay {
                        if state.loading { CoffeePeekNativeLoader(size: 32).accessibilityHidden(true) }
                        else { Image(systemName: "wifi.slash").font(.largeTitle).foregroundStyle(CoffeePeekNativeStyle.secondary).accessibilityHidden(true) }
                    }
            }
        }
        .aspectRatio(1, contentMode: .fit).frame(maxWidth: 360)
        .clipShape(RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusBlock))
    }

    private func result(_ visit: IosLoyaltyShownVisit, latest: Bool) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(strings.text(visit.title)).font(CoffeePeekNativeStyle.font(latest ? .title1 : .headline))
                .foregroundStyle(CoffeePeekNativeStyle.secondaryAccent)
            Text(visit.detail)
        }
        .frame(maxWidth: .infinity, alignment: .leading).padding(16)
        .background(CoffeePeekNativeStyle.surface, in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusBlock))
        .accessibilityElement(children: .combine)
    }
}

@MainActor
private func loyaltyQrPreview(offline: Bool) -> some View {
    LoyaltyNativeQrContent(state: IosLoyaltyShopQrState(
        shops: [IosLoyaltyChoice(id: "a", title: "Marks"), IosLoyaltyChoice(id: "b", title: "Why Knot?")], selectedShopId: "a", shopName: "Marks",
        url: offline ? nil : "https://coffeepeek.by/coffee-shops/marks?checkin=1&qr=preview", loading: false,
        status: IosLoyaltyText(key: offline ? "loyalty_qr_offline" : "loyalty_qr_hint", arguments: []), failed: offline,
        visits: offline ? [] : [IosLoyaltyShownVisit(id: "v", title: IosLoyaltyText(key: "loyalty_received_stamp", arguments: ["4", "7"]), detail: "Латте · 14:05:09")]),
        strings: .loyalty("ru"), choose: { _ in }, close: {})
}

private func printableCheckInQr(_ link: String) -> UIImage? {
    guard let filter = CIFilter(name: "CIQRCodeGenerator") else { return nil }
    filter.setValue(Data(link.utf8), forKey: "inputMessage")
    filter.setValue("M", forKey: "inputCorrectionLevel")
    guard let output = filter.outputImage, let bitmap = CIContext().createCGImage(output, from: output.extent) else { return nil }
    let code = UIImage(cgImage: bitmap)
    let format = UIGraphicsImageRendererFormat()
    format.scale = 1
    return UIGraphicsImageRenderer(size: CGSize(width: 1024, height: 1024), format: format).image { context in
        UIColor.white.setFill()
        context.fill(CGRect(x: 0, y: 0, width: 1024, height: 1024))
        context.cgContext.interpolationQuality = .none
        code.draw(in: CGRect(x: 164, y: 164, width: 696, height: 696))
    }
}

#Preview("Loyalty QR light") { loyaltyQrPreview(offline: false).preferredColorScheme(.light) }
#Preview("Loyalty QR offline dark") { loyaltyQrPreview(offline: true).preferredColorScheme(.dark) }
