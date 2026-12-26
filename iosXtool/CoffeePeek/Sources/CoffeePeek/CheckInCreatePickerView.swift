import ComposeApp
import SwiftUI
import UIKit

@MainActor
func makeCheckInCreatePickerController(picker: IosCheckInCreatePicker) -> UIViewController {
    CheckInCreatePickerController(picker: picker)
}

private final class CheckInCreatePickerController: UIHostingController<CheckInCreatePickerView>,
    UIAdaptivePresentationControllerDelegate {
    private let picker: IosCheckInCreatePicker
    private var contentHeight: CGFloat?
    private var observation: IosHomeCheckInObservation?

    init(picker: IosCheckInCreatePicker) {
        self.picker = picker
        super.init(rootView: CheckInCreatePickerView(
            strings: CheckInCreatePickerStrings(languageTag: picker.languageTag),
            shops: picker.currentShops(),
            dismiss: { picker.dismiss() },
            shop: { picker.chooseShop(id: $0) },
            otherShop: { picker.chooseOtherShop() },
            home: { picker.chooseHome() },
            shelfBag: { picker.chooseShelfBag() }
        ))
        modalPresentationStyle = .pageSheet
        rootView.heightChanged = { [weak self] height in self?.updateHeight(height) }
        sheetPresentationController?.detents = [.custom(identifier: .init("check-in-create-content")) { [weak self] context in
            guard let self else { return nil }
            return min(self.contentHeight ?? self.initialContentHeight(), context.maximumDetentValue)
        }]
        sheetPresentationController?.prefersGrabberVisible = true
        sheetPresentationController?.prefersScrollingExpandsWhenScrolledToEdge = false
        sheetPresentationController?.prefersEdgeAttachedInCompactHeight = true
        observation = picker.observeShops { [weak self] in self?.rootView.shops = $0 }
    }

    isolated deinit { observation?.cancel() }

    @MainActor required dynamic init?(coder aDecoder: NSCoder) { return nil }

    private func initialContentHeight() -> CGFloat {
        let width = view.bounds.width > 0 ? view.bounds.width : presentingViewController?.view.bounds.width ?? 320
        let measuring = UIHostingController(rootView: rootView.content)
        return ceil(measuring.sizeThatFits(in: CGSize(width: width, height: .greatestFiniteMagnitude)).height)
    }

    private func updateHeight(_ height: CGFloat) {
        let height = ceil(height)
        guard height > 0, contentHeight != height else { return }
        contentHeight = height
        guard viewIfLoaded?.window != nil else { sheetPresentationController?.invalidateDetents(); return }
        // The shops arrive in the open menu: the sheet grows with them instead of jumping.
        sheetPresentationController?.animateChanges { sheetPresentationController?.invalidateDetents() }
    }

    override func viewDidAppear(_ animated: Bool) {
        super.viewDidAppear(animated)
        presentationController?.delegate = self
        picker.visibilityChanged(visible: true)
    }

    override func viewWillDisappear(_ animated: Bool) {
        super.viewWillDisappear(animated)
        picker.visibilityChanged(visible: false)
    }

    func presentationControllerDidDismiss(_ presentationController: UIPresentationController) {
        picker.dismiss()
    }
}

private struct CheckInCreatePickerView: View {
    let strings: CheckInCreatePickerStrings
    var shops: IosCheckInCreateShops
    let dismiss: () -> Void
    let shop: (String) -> Void
    let otherShop: () -> Void
    let home: () -> Void
    let shelfBag: () -> Void
    var heightChanged: (CGFloat) -> Void = { _ in }

    var body: some View {
        ScrollView {
            content.onGeometryChange(for: CGFloat.self) { $0.size.height } action: { heightChanged($0) }
        }
        .scrollBounceBehavior(.basedOnSize)
        .background(CoffeePeekNativeStyle.background.ignoresSafeArea())
    }

    var content: some View {
        VStack(alignment: .leading, spacing: 12) {
            heading
            shopCard
            choice("home", icon: "house.fill", action: home)
            choice("shelf", icon: "camera.fill", action: shelfBag)
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 24)
        .frame(maxWidth: 560)
        .frame(maxWidth: .infinity)
        .fixedSize(horizontal: false, vertical: true)
    }

    private var heading: some View {
        HStack(spacing: 8) {
            Text(strings.text("title"))
                .font(CoffeePeekNativeStyle.font(.title3))
                .foregroundStyle(CoffeePeekNativeStyle.foreground)
                .accessibilityAddTraits(.isHeader)
                .frame(maxWidth: .infinity, alignment: .leading)
            Button(action: dismiss) {
                Image(systemName: "xmark")
                    .font(.body.weight(.semibold))
                    .foregroundStyle(CoffeePeekNativeStyle.foreground)
                    .frame(width: 44, height: 44)
                    .background(CoffeePeekNativeStyle.surface, in: Circle())
                    .overlay(Circle().strokeBorder(CoffeePeekNativeStyle.border))
            }
            .buttonStyle(.plain)
            .accessibilityLabel(Text(strings.text("close")))
        }
    }

    /// The coffee shops the person probably means are one tap away; the card itself opens the full choice.
    private var shopCard: some View {
        VStack(spacing: 0) {
            Button(action: otherShop) { title("shop", hint: shops.hintKey, icon: "location.fill") }.buttonStyle(.plain)
            ForEach(shops.items, id: \.id) { item in
                shopRow(item.title, distance: item.distance) { shop(item.id) }
            }
            shopRow(strings.text(shops.items.isEmpty ? "shop.choose" : "shop.other"), symbol: "magnifyingglass", action: otherShop)
        }
        .modifier(CheckInCreateCard())
    }

    private func shopRow(_ name: String, distance: String? = nil, symbol: String? = nil,
                         action: @escaping () -> Void) -> some View {
        VStack(spacing: 0) {
            Rectangle().fill(CoffeePeekNativeStyle.border).frame(height: 1).padding(.horizontal, 12).accessibilityHidden(true)
            Button(action: action) {
                HStack(spacing: 8) {
                    if let symbol { Image(systemName: symbol).font(.system(size: 16, weight: .medium)).accessibilityHidden(true) }
                    Text(name).font(CoffeePeekNativeStyle.font(.body)).lineLimit(2).multilineTextAlignment(.leading)
                        .frame(maxWidth: .infinity, alignment: .leading)
                    if let distance {
                        Text(distance).font(CoffeePeekNativeStyle.font(.caption))
                            .foregroundStyle(CoffeePeekNativeStyle.secondary).fixedSize()
                    }
                    Image(systemName: "chevron.forward").font(.system(size: 12, weight: .semibold))
                        .foregroundStyle(symbol == nil ? CoffeePeekNativeStyle.secondary : CoffeePeekNativeStyle.secondaryAccent)
                        .accessibilityHidden(true)
                }
                .foregroundStyle(symbol == nil ? CoffeePeekNativeStyle.foreground : CoffeePeekNativeStyle.secondaryAccent)
                .padding(.horizontal, 12).padding(.vertical, 8).frame(minHeight: 48).contentShape(Rectangle())
            }
            .buttonStyle(.plain)
        }
    }

    private func choice(_ key: String, icon: String, action: @escaping () -> Void) -> some View {
        Button(action: action) { title(key, hint: "\(key).hint", icon: icon).modifier(CheckInCreateCard()) }
            .buttonStyle(.plain)
    }

    private func title(_ key: String, hint: String, icon: String) -> some View {
        HStack(spacing: 12) {
            Image(systemName: icon)
                .font(.body.weight(.semibold))
                .foregroundStyle(CoffeePeekNativeStyle.onAccent)
                .frame(width: 40, height: 40)
                .background(CoffeePeekNativeStyle.accent, in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusPhoto))
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 3) {
                Text(strings.text(key))
                    .font(CoffeePeekNativeStyle.font(.headline))
                    .foregroundStyle(CoffeePeekNativeStyle.foreground)
                Text(strings.text(hint))
                    .font(CoffeePeekNativeStyle.font(.caption))
                    .foregroundStyle(CoffeePeekNativeStyle.secondary)
            }
            .multilineTextAlignment(.leading)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(12)
        .contentShape(Rectangle())
    }
}

private struct CheckInCreateCard: ViewModifier {
    func body(content: Content) -> some View {
        content
            .background(CoffeePeekNativeStyle.surface, in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusBlock))
            .overlay(RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusBlock).strokeBorder(CoffeePeekNativeStyle.border).allowsHitTesting(false))
    }
}

private struct CheckInCreatePickerStrings {
    private let bundle: Bundle

    init(languageTag: String) {
        let url = Bundle.main.url(forResource: languageTag, withExtension: "lproj")
        bundle = url.flatMap { Bundle(url: $0) } ?? .main
    }

    func text(_ key: String) -> String {
        bundle.localizedString(forKey: key, value: nil, table: "NativeCheckInCreate")
    }
}

@MainActor
private func checkInCreatePreview(_ language: String, shops: Bool = true) -> some View {
    let items = shops ? [IosCheckInCreateShop(id: "first", title: "The Coffee Room", distance: "590 m"),
                         IosCheckInCreateShop(id: "second", title: "CoffeePeek Specialty", distance: nil)] : []
    return CheckInCreatePickerView(strings: CheckInCreatePickerStrings(languageTag: language),
        shops: IosCheckInCreateShops(hintKey: shops ? "shop.recent" : "shop.hint", items: items),
        dismiss: {}, shop: { _ in }, otherShop: {}, home: {}, shelfBag: {})
}

#Preview("Light") { checkInCreatePreview("ru").preferredColorScheme(.light) }
#Preview("Dark") { checkInCreatePreview("be").preferredColorScheme(.dark) }
#Preview("No shops light") { checkInCreatePreview("ru", shops: false).preferredColorScheme(.light) }
#Preview("No shops dark") { checkInCreatePreview("ru", shops: false).preferredColorScheme(.dark) }
#Preview("Small viewport and large text") {
    checkInCreatePreview("en").dynamicTypeSize(.accessibility3)
        .frame(width: 320, height: 480).preferredColorScheme(.light)
}
