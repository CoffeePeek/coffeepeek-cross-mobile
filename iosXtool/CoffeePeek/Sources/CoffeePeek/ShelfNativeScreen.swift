import ComposeApp
import SwiftUI
import UIKit

@MainActor
func makeShelfController(screen: IosShelfScreen) -> UIViewController {
    ShelfNativeHostingController(screen: screen)
}

@MainActor
protocol CoffeePeekNativeShelfSettingsPresenting: AnyObject {
    func showShelfSettings()
}

private final class ShelfNativeHostingController: UIHostingController<ShelfNativeHost>, CoffeePeekNativeShelfSettingsPresenting {
    private let model: ShelfNativeModel
    init(screen: IosShelfScreen) {
        let model = ShelfNativeModel(screen)
        self.model = model
        super.init(rootView: ShelfNativeHost(model: model))
    }
    @MainActor required dynamic init?(coder: NSCoder) { return nil }
    func showShelfSettings() { model.requestSettings() }
    isolated deinit { model.screen.close() }
}

@MainActor
final class ShelfNativeModel: ObservableObject {
    let screen: IosShelfScreen
    let strings: ShelfNativeStrings
    @Published var state: IosShelfState
    @Published private(set) var settingsRequest: UUID?
    private var observation: IosShelfObservation?
    private var visible = false
    private var presentingSettings = false

    init(_ screen: IosShelfScreen) {
        self.screen = screen
        strings = ShelfNativeStrings(screen.languageTag)
        state = screen.current()
    }
    func appear() {
        visible = true
        guard observation == nil else { return }
        state = screen.current()
        observation = screen.observe { [weak self] in self?.state = $0 }
        if screen.kind == "shelf" || screen.kind == "public" { action("refresh") }
    }
    func disappear() {
        visible = false
        screen.stopCamera()
        pauseWhenHidden()
    }
    func settingsVisibility(_ showing: Bool) {
        presentingSettings = showing
        pauseWhenHidden()
    }
    func requestSettings() {
        guard screen.kind == "shelf" && state.active && !presentingSettings else { return }
        settingsRequest = UUID()
    }
    private func pauseWhenHidden() {
        // Full-screen brewing and shelf settings retain their account observation until dismissal.
        guard !visible && !state.brewing && !presentingSettings else { return }
        observation?.cancel()
        observation = nil
    }
    func action(_ value: String, _ id: String? = nil) { screen.action(value: value, id: id) }
    func send(_ intent: ShelfNativeAddIntent) {
        switch intent {
        case .command(let value): action(value)
        case .query(let value): screen.query(value: value)
        case .coffee(let slug): screen.coffee(slug: slug)
        case .roaster(let value): screen.roaster(value: value)
        case .weight(let grams): screen.weight(grams: grams.map { KotlinInt(int: Int32($0)) })
        case .grind(let value): screen.grind(value: value)
        case .purpose(let value): screen.purpose(value: value)
        case .date(let value): screen.date(value: value)
        case .save(let later): screen.save(later: later)
        case .corner(let index, let x, let y): screen.moveCorner(index: Int32(index), x: Float(x), y: Float(y))
        }
    }
    isolated deinit { observation?.cancel() }
}

private struct ShelfNativeHost: View {
    @ObservedObject var model: ShelfNativeModel

    var body: some View {
        Group {
            if !model.state.active { Color.clear }
            else if model.screen.kind == "add" { ShelfNativeAddScreen(model: model) }
            else if model.screen.kind == "bag" { ShelfNativeBagScreen(model: model) }
            else { ShelfNativeGridScreen(model: model) }
        }
        .font(CoffeePeekNativeStyle.font(15))
        .foregroundStyle(CoffeePeekNativeStyle.foreground)
        .tint(CoffeePeekNativeStyle.accent)
        .background(CoffeePeekNativeStyle.background)
        .onAppear(perform: model.appear)
        .onDisappear(perform: model.disappear)
    }
}

struct ShelfNativeStrings {
    private let bundle: Bundle
    private let slavic: Bool
    init(_ language: String) {
        // Belarusian has no shelf table yet and keeps the Russian copy; other missing languages fall back to English.
        let url = Bundle.main.url(forResource: language, withExtension: "lproj")
        let translated = url.flatMap { Bundle(url: $0) }
        let fallbackTag = language.hasPrefix("be") ? "ru" : "en"
        let fallback = Bundle.main.url(forResource: fallbackTag, withExtension: "lproj").flatMap { Bundle(url: $0) }
        bundle = translated?.url(forResource: "NativeShelf", withExtension: "strings") != nil ? translated! : (fallback ?? .main)
        slavic = language.hasPrefix("ru") || language.hasPrefix("be")
    }
    subscript(_ key: String) -> String { bundle.localizedString(forKey: key, value: nil, table: "NativeShelf") }
    func count(_ stem: String, _ value: Int) -> String {
        let tail = value % 100
        let form = !slavic ? (value == 1 ? "one" : "many")
            : (11...14).contains(tail) ? "many" : value % 10 == 1 ? "one" : (2...4).contains(value % 10) ? "few" : "many"
        return String(format: self["shelf_\(stem)_\(form)"], value)
    }
    func age(_ days: Int) -> String { days < 14 ? count("days", days) : count("weeks", days / 7) }
    func weight(_ grams: Int) -> String {
        guard grams >= 1000 else { return String(format: self["shelf_weight_g"], grams) }
        let tenths = (grams + 50) / 100
        let value = tenths % 10 == 0 ? "\(tenths / 10)" : "\(tenths / 10)\(slavic ? "," : ".")\(tenths % 10)"
        return String(format: self["shelf_weight_kg"], value)
    }
    func date(_ value: String) -> String {
        let parts = value.split(separator: "-").compactMap { Int($0) }
        guard parts.count == 3 else { return value }
        let month = self["shelf_month_of_\(parts[1])"]
        if parts[0] == Calendar.current.component(.year, from: Date()) { return String(format: self["shelf_date"], parts[2], month) }
        return String(format: self["shelf_date_year"], parts[2], month, parts[0])
    }
    func issue(_ issue: String?) -> String {
        let key = ["Offline": "offline", "Timeout": "offline", "Unavailable": "offline", "SignedOut": "signed_out",
                   "AccountChanged": "signed_out", "Unauthorized": "signed_out", "Stale": "stale", "NotFound": "not_found", "PhotoUpload": "photo_upload",
                   "ShelfFull": "shelf_full", "BeanUnavailable": "bean_unavailable"][issue ?? ""] ?? "generic"
        return self["shelf_error_\(key)"]
    }
    func scanIssue(_ value: String) -> String {
        let key = ["OutOfMemory": "shelf_scan_failed_memory", "ModelMissing": "shelf_scan_failed_model",
                   "ModelDownload": "shelf_scanner_download_failed", "UnreadablePhoto": "shelf_scan_failed_photo",
                   "InvalidFrame": "shelf_crop_invalid"][value] ?? "shelf_scan_failed"
        return self[key]
    }
    func addMessage(_ value: String) -> String {
        if value == "PhotoUnreadable" { return self["shelf_scan_failed_photo"] }
        if value.hasPrefix("Scan:") { return scanIssue(String(value.dropFirst(5))) }
        return issue(value)
    }
    func reason(_ value: String) -> String {
        let key = ["EdgesNotFound": "edges", "NotWholeBag": "whole", "TooFar": "far", "OutOfFrame": "frame",
                   "ObjectsOnBag": "objects", "BagCovered": "covered", "Tilted": "tilted", "MoveCloser": "closer", "Glare": "glare"][value] ?? "edges"
        return self["shelf_reason_\(key)"]
    }
}

struct ShelfNativeCover: View {
    let screen: IosShelfScreen
    let item: IosShelfItem
    var sitsOnShelf = false
    /// Marks a just-added bag, as Android does: an outline and this badge on the card itself, not on its empty slot.
    var newBadge: String? = nil
    @State private var ratio: CGFloat?

    var body: some View {
        GeometryReader { geometry in
            let card = fitted(geometry.size)
            CoffeePeekCardImage(url: item.hasPhoto ? item.id : nil, symbol: nil, fits: true, loadImage: { id, receive in
                let request = screen.loadCover(id: id, receive: receive)
                return CoffeePeekCardImageRequest { request.cancel() }
            }, decoded: { if $0.width > 0 && $0.height > 0 { ratio = $0.width / $0.height } })
            .frame(width: card.width, height: card.height)
            .clipShape(RoundedRectangle(cornerRadius: 8))
            .overlay { if newBadge != nil { RoundedRectangle(cornerRadius: 8).strokeBorder(CoffeePeekNativeStyle.accent, lineWidth: 2) } }
            .overlay(alignment: .topTrailing) { if let newBadge { badge(newBadge).offset(x: 6, y: -8) } }
            .frame(width: geometry.size.width, height: geometry.size.height, alignment: sitsOnShelf ? .bottom : .center)
        }
    }

    /// The decoded card at its own proportions, as large as fits; the whole slot until the photo is known.
    private func fitted(_ slot: CGSize) -> CGSize {
        guard let ratio, slot.width > 0, slot.height > 0 else { return slot }
        return slot.width / slot.height > ratio ? CGSize(width: slot.height * ratio, height: slot.height)
            : CGSize(width: slot.width, height: slot.width / ratio)
    }

    private func badge(_ text: String) -> some View {
        Text(text).font(CoffeePeekNativeStyle.font(11, weight: "Bold")).foregroundStyle(CoffeePeekNativeStyle.onAccent)
            .padding(.horizontal, 6).padding(.vertical, 2)
            .background(CoffeePeekNativeStyle.accent, in: RoundedRectangle(cornerRadius: 6))
    }
}

struct ShelfNativeHeader: View {
    let title: String
    let back: String
    let onBack: () -> Void
    var body: some View {
        CoffeePeekNativeNavigationHeader(title: title, backLabel: back, back: onBack)
    }
}

#Preview("Shelf header light") {
    ShelfNativeHeader(title: "Shelf", back: "Back", onBack: {}).preferredColorScheme(.light)
}
#Preview("Shelf header dark") {
    ShelfNativeHeader(title: "Shelf", back: "Back", onBack: {}).preferredColorScheme(.dark)
}

struct ShelfNativeStatus: View {
    let message: String
    let retry: String
    let onRetry: () -> Void
    var body: some View {
        VStack(spacing: 12) {
            Text(message).multilineTextAlignment(.center)
            Button(retry, action: onRetry).buttonStyle(.bordered)
        }.frame(maxWidth: .infinity).padding(24)
    }
}

enum ShelfNativeAddIntent {
    case command(String), query(String), coffee(String), roaster(String), weight(Int?), grind(String?), purpose(String?), date(String?), save(Bool)
    case corner(Int, Double, Double)
}

func shelfNativePreviewItem(id: String = "preview") -> IosShelfItem {
    IosShelfItem(id: id, title: "Santa Rosa", roaster: "Coffee Roaster", grams: KotlinInt(int: 250),
        grind: "Beans", purpose: "Filter", roastedOn: nil, addedOn: nil, finishedOn: nil, days: nil, roastDays: nil,
        rating: nil, buyAgain: nil, hasPhoto: false, hasCoffee: false)
}

func shelfNativePreviewState(items: [IosShelfItem]? = nil) -> IosShelfState {
    let item = shelfNativePreviewItem()
    return IosShelfState(active: true, items: items ?? [item], loading: false, failed: false, visible: true,
        finishingId: nil, arrivingId: nil, grams: KotlinInt(int: 250), roasters: 1, undo: false, failure: nil,
        item: item, missing: false, archived: false, deleting: false, busy: false, brewing: false,
        brewsLoading: false, brewsFailed: false, leftGrams: nil, brews: [], visibility: false,
        visibilityEnabled: true, visibilityLoading: false, visibilityFailed: false, revision: 0, add: nil,
        messageKey: nil, finishRating: 5, finishBuyAgain: nil, visibilityError: nil)
}
