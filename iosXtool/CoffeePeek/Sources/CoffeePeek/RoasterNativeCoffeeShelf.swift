import ComposeApp
import SwiftUI

/// Available coffees on glass shelves, three bags each. While more exist, scrolling to the end
/// automatically loads the next page (with an inline retry if a page fails).
struct RoasterNativeCoffeeShelf: View {
    let shelf: IosRoasterCoffeeShelf
    let strings: OwnProfileStrings
    let loader: CoffeePeekCardImageLoader
    let open: (String) -> Void
    let loadMore: () -> Void
    var showsTitle: Bool = true
    @ScaledMetric(relativeTo: .body) private var bagHeight: CGFloat = 136

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            if showsTitle {
                Text(strings["roaster_coffees_title"]).font(CoffeePeekNativeStyle.font(22, weight: "Bold", relativeTo: .title2))
                    .accessibilityAddTraits(.isHeader)
            }
            if shelf.items.isEmpty { Text(strings["roaster_coffees_empty"]).foregroundStyle(CoffeePeekNativeStyle.secondary) }
            ForEach(Array(stride(from: 0, to: shelf.items.count, by: 3)), id: \.self) { start in
                row(Array(shelf.items[start..<min(start + 3, shelf.items.count)]), interactive: true)
            }
            if shelf.hasMore { more }
        }.padding(.horizontal, 16)
    }

    private func row(_ bags: [IosRoasterShelfBag], interactive: Bool) -> some View {
        ZStack(alignment: .topLeading) {
            HStack(alignment: .top, spacing: 12) {
                ForEach(0..<3, id: \.self) { index in
                    if index < bags.count { tile(bags[index], interactive: interactive) } else { Color.clear.frame(maxWidth: .infinity, maxHeight: 1) }
                }
            }
            CoffeePeekNativeShelfRail().frame(height: 32).offset(y: bagHeight - 13).allowsHitTesting(false)
        }
    }

    private func tile(_ bag: IosRoasterShelfBag, interactive: Bool) -> some View {
        Button { open(bag.slug) } label: {
            VStack(alignment: .leading, spacing: 4) {
                RoasterNativeShelfBagImage(bag: bag, loader: loader).frame(height: bagHeight)
                Spacer().frame(height: 32 - 13)
                Text(bag.name).font(CoffeePeekNativeStyle.font(15, weight: "SemiBold", relativeTo: .subheadline)).lineLimit(2)
                Text(price(bag)).font(CoffeePeekNativeStyle.font(13, relativeTo: .footnote)).foregroundStyle(CoffeePeekNativeStyle.secondary)
            }.frame(maxWidth: .infinity, alignment: .leading).contentShape(Rectangle())
        }
        .buttonStyle(.plain).disabled(!interactive)
        .accessibilityElement(children: .combine)
        .accessibilityHint(String(format: strings["roaster_open_coffee"], bag.name))
    }

    private func price(_ bag: IosRoasterShelfBag) -> String {
        if let weight = bag.weight { return String(format: strings["roaster_coffee_price_weight"], bag.price, bag.currency, weight) }
        return String(format: strings["roaster_coffee_price"], bag.price, bag.currency)
    }

    private var more: some View {
        VStack(spacing: 8) {
            if shelf.loadMoreFailed {
                Text(strings["roaster_coffees_load_failed"]).multilineTextAlignment(.center)
                CoffeePeekNativeActionButton(title: strings["roaster_detail_retry"], busy: shelf.loadingMore, action: loadMore)
                    .fixedSize()
            } else {
                CoffeePeekNativeLoader(label: strings["roaster_loading"], size: 24)
                    .frame(maxWidth: .infinity, minHeight: 44)
                    .onGeometryChange(for: Bool.self) { proxy in
                        guard let bounds = proxy.bounds(of: .scrollView) else { return false }
                        let footer = proxy.frame(in: .scrollView)
                        let visible = footer.intersection(CGRect(origin: .zero, size: bounds.size))
                        return footer.height > 0 && !visible.isEmpty && visible.height >= footer.height / 2
                    } action: { isVisible in
                        if isVisible && !shelf.loadingMore && !shelf.loadMoreFailed { loadMore() }
                    }
                    .id(shelf.items.count)
            }
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 12)
    }
}

/// A cutout stands on the shelf with a contact shadow; a card, or a cutout that cannot be loaded, shows the photo.
private struct RoasterNativeShelfBagImage: View {
    let bag: IosRoasterShelfBag
    let loader: CoffeePeekCardImageLoader
    @State private var cutoutFailed = false

    var body: some View {
        if let cutout = bag.cutout, !cutoutFailed {
            CoffeePeekCardImage(url: cutout, symbol: nil, fits: true, imageAlignment: .bottom, loadImage: failureAware)
                .background(alignment: .bottom) {
                    Ellipse().fill(RadialGradient(colors: [.black.opacity(0.3), .clear], center: .center, startRadius: 0, endRadius: 40))
                        .frame(height: 12).padding(.horizontal, 12).offset(y: 4)
                }
        } else {
            CoffeePeekCardImage(url: bag.photo, symbol: nil, loadImage: loader)
                .clipShape(RoundedRectangle(cornerRadius: 12))
                .shadow(color: .black.opacity(0.16), radius: 4, x: 0, y: 4)
        }
    }

    /// Public catalogue images answer nil only when they cannot be loaded.
    private var failureAware: CoffeePeekCardImageLoader {
        { url, receive in
            loader(url) { image in
                if image == nil { cutoutFailed = true }
                receive(image)
            }
        }
    }
}

@MainActor
private func roasterCoffeeShelfPreview(_ language: String, loading: Bool = false, failed: Bool = false) -> some View {
    let bags = (0..<12).map { index in
        IosRoasterShelfBag(slug: "coffee-\(index)", name: ["Ethiopia Guji", "Colombia Huila", "Kenya AA"][index % 3],
            price: "\(32 + index)", currency: "BYN", weight: index % 4 == 3 ? nil : "250",
            cutout: index % 2 == 0 ? "preview-cutout" : nil, photo: nil)
    }
    return ScrollView {
        RoasterNativeCoffeeShelf(shelf: IosRoasterCoffeeShelf(items: Array(bags.prefix(9)), previewItems: Array(bags.suffix(3)),
            hasMore: true, loadingMore: loading, loadMoreFailed: failed),
            strings: OwnProfileStrings(languageTag: language, table: "NativeRoaster"),
            loader: { _, receive in receive(nil); return nil }, open: { _ in }, loadMore: {})
    }.background(CoffeePeekNativeStyle.background)
}
#Preview("Roaster coffee shelf light") { roasterCoffeeShelfPreview("ru").preferredColorScheme(.light) }
#Preview("Roaster coffee shelf dark") { roasterCoffeeShelfPreview("be").preferredColorScheme(.dark) }
#Preview("Roaster coffee shelf loading light") { roasterCoffeeShelfPreview("ru", loading: true).preferredColorScheme(.light) }
#Preview("Roaster coffee shelf loading dark") { roasterCoffeeShelfPreview("be", loading: true).preferredColorScheme(.dark) }
#Preview("Roaster coffee shelf failed light") { roasterCoffeeShelfPreview("ru", failed: true).preferredColorScheme(.light) }
#Preview("Roaster coffee shelf failed dark") { roasterCoffeeShelfPreview("be", failed: true).preferredColorScheme(.dark) }
