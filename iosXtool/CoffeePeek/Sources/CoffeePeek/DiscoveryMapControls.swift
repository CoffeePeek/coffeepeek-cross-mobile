import ComposeApp
import SwiftUI
import UIKit

struct DiscoveryMapControls: View {
    let state: IosDiscoveryState
    let actions: DiscoveryNativeActions
    let headerHeight: CGFloat

    private func text(_ key: String) -> String { state.labels[key] ?? "" }

    private var windowBottomSafeInset: CGFloat {
        UIApplication.shared.connectedScenes
            .compactMap { $0 as? UIWindowScene }
            .flatMap(\.windows)
            .first(where: \.isKeyWindow)?
            .safeAreaInsets.bottom ?? 34
    }

    var body: some View {
        VStack(spacing: 8) {
            if state.truncated && !state.showSuggestions { notice(text("truncated")) }
            if state.viewportFailed && state.mapShops.isEmpty {
                VStack(spacing: 6) {
                    Text(text("map-failed"))
                    Button(text("retry")) { actions.call("retry-map") }
                }.padding(12).background(.regularMaterial, in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusBlock))
            }
            if state.showSuggestions { suggestions }
            Spacer(minLength: 8)
            mapActions
            if !state.picker { DiscoveryQuickFilterRow(chips: state.chips, actions: actions, placesFirst: true) }
            selection
        }
        .padding(.top, headerHeight)
        // Clear only the home indicator (the tab bar is hidden on the expanded map) so swipes work cleanly.
        .padding(.bottom, max(16, windowBottomSafeInset + 12))
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }

    private var mapActions: some View {
        HStack(spacing: 12) {
            if state.picker { listButton }
            Spacer(minLength: 0)
            control("location", label: text("location"), action: "location")
        }.padding(.horizontal, 16)
    }

    private var listButton: some View {
        Button { actions.call("map") } label: {
            Label(text("list"), systemImage: "list.bullet")
                .font(CoffeePeekNativeStyle.font(.callout, weight: "SemiBold"))
                .foregroundStyle(CoffeePeekNativeStyle.foreground)
                .padding(.horizontal, 16).frame(minHeight: 48).discoveryGlass(in: Capsule())
        }.buttonStyle(.plain)
    }

    /// As tall as its rows; it scrolls only when large text leaves no room for them.
    private var suggestions: some View {
        ViewThatFits(in: .vertical) {
            suggestionRows
            ScrollView { suggestionRows }
        }
        .background(CoffeePeekNativeStyle.surface, in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusCard))
        .clipShape(RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusCard))
        .overlay { RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusCard).strokeBorder(CoffeePeekNativeStyle.border, lineWidth: 1).allowsHitTesting(false) }
        .padding(.horizontal, 16)
    }

    @ViewBuilder private var suggestionRows: some View {
        if state.searchLoading {
            VStack(spacing: 0) {
                ForEach(0..<3, id: \.self) { index in
                    if index > 0 { suggestionDivider }
                    suggestionRow {
                        RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusPhoto).fill(CoffeePeekNativeStyle.surfaceVariant).frame(width: 48, height: 48)
                        suggestionText(title: "CoffeePeek", details: "000 m · CoffeePeek street").redacted(reason: .placeholder)
                    }
                }
            }.accessibilityElement(children: .ignore).accessibilityLabel(text("loading"))
        } else if state.searchFailed {
            suggestionMessage("map-search-failed")
        } else if state.suggestions.isEmpty {
            suggestionMessage("map-search-empty")
        } else {
            VStack(spacing: 0) {
                ForEach(state.suggestions, id: \.id) { shop in
                    if shop.id != state.suggestions.first?.id { suggestionDivider }
                    suggestionButton(shop)
                }
            }
        }
    }

    private func suggestionButton(_ shop: IosDiscoveryShop) -> some View {
        Button { actions.call("suggestion", shop.id) } label: {
            suggestionRow {
                CoffeePeekCardImage(url: shop.photoUrl, symbol: nil, loadImage: actions.image)
                    .frame(width: 48, height: 48).clipShape(RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusPhoto)).accessibilityHidden(true)
                suggestionText(title: shop.title, details: suggestionDetails(shop))
                if let rating = shop.rating {
                    HStack(spacing: 4) {
                        Image(systemName: "star.fill").foregroundStyle(CoffeePeekNativeStyle.accent).accessibilityHidden(true)
                        Text(rating).foregroundStyle(CoffeePeekNativeStyle.foreground)
                    }.font(CoffeePeekNativeStyle.font(.caption)).fixedSize()
                }
            }.contentShape(Rectangle())
        }.buttonStyle(.plain)
    }

    /// Never blank: the kind stands in when the shop has no distance, wave or address.
    private func suggestionDetails(_ shop: IosDiscoveryShop) -> String {
        let parts = [shop.distance, shop.decoration?.waveLabel, shop.address].compactMap { $0 }.filter { !$0.isEmpty }
        return parts.isEmpty ? shop.kind : parts.joined(separator: " · ")
    }

    private func suggestionText(title: String, details: String) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(title).font(CoffeePeekNativeStyle.font(.callout, weight: "SemiBold")).foregroundStyle(CoffeePeekNativeStyle.foreground)
            Text(details).font(CoffeePeekNativeStyle.font(.caption)).foregroundStyle(CoffeePeekNativeStyle.secondary)
        }.lineLimit(1).frame(maxWidth: .infinity, alignment: .leading)
    }

    private func suggestionMessage(_ key: String) -> some View {
        suggestionRow {
            Image(systemName: "magnifyingglass").font(.system(size: 18)).accessibilityHidden(true)
            Text(text(key)).font(CoffeePeekNativeStyle.font(.callout)).frame(maxWidth: .infinity, alignment: .leading)
        }.foregroundStyle(CoffeePeekNativeStyle.secondary)
    }

    private func suggestionRow<Content: View>(@ViewBuilder content: () -> Content) -> some View {
        HStack(spacing: 12, content: content).padding(.horizontal, 12).padding(.vertical, 10).frame(minHeight: 68)
    }

    private var suggestionDivider: some View {
        Rectangle().fill(CoffeePeekNativeStyle.border).frame(height: 1).padding(.leading, 72)
    }

    @ViewBuilder private var selection: some View {
        if let selectedZone = state.selectedZone {
            VStack(alignment: .leading, spacing: 8) {
                HStack {
                    Text(selectedZone.title).font(CoffeePeekNativeStyle.font(.headline))
                    Spacer()
                    control("xmark", label: text("zone-close"), action: "zone-close")
                }
                if let description = selectedZone.summary, !description.isEmpty { Text(description) }
                Button { actions.call("zone-shops") } label: {
                    Text(text("zone-shops") + " (\(selectedZone.count))")
                }
            }.padding(16).background(.regularMaterial, in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusCard)).padding(.horizontal, 16)
        } else if !state.mapShops.isEmpty {
            DiscoveryMapCarousel(shops: state.mapShops, selectedId: state.selectedShopId,
                labels: state.labels, actions: actions, picker: state.picker).id(state.mapShops.map(\.id))
        }
    }

    private func notice(_ message: String) -> some View {
        Text(message).font(CoffeePeekNativeStyle.font(.small)).padding(10)
            .background(.regularMaterial, in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusPhoto)).padding(.horizontal, 16)
    }

    private func control(_ symbol: String, label: String, action: String) -> some View {
        Button { actions.call(action) } label: {
            Image(systemName: symbol).font(.system(size: 20))
                .foregroundStyle(CoffeePeekNativeStyle.foreground)
                .frame(width: 48, height: 48).discoveryGlass(in: Circle())
        }.buttonStyle(.plain).accessibilityLabel(label)
    }
}

private struct DiscoveryMapCarousel: View {
    let shops: [IosDiscoveryShop]
    let selectedId: String?
    let labels: [String: String]
    let actions: DiscoveryNativeActions
    let picker: Bool
    @State private var page = 0
    @State private var initialized = false
    @State private var recentering = false
    @State private var cardHeight: CGFloat = 0
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    private var minimumHeight: CGFloat { dynamicTypeSize.isAccessibilitySize ? 200 : 120 }

    var body: some View {
        TabView(selection: $page) {
            ForEach(0..<(shops.count > 1 ? shops.count * 3 : shops.count), id: \.self) { index in
                let shop = shops[index % shops.count]
                DiscoveryShopCard(shop: shop, picker: false, compact: true, labels: labels, actions: actions,
                    action: shop.id == selectedId ? "map-open" : "map-select", chooseTitle: picker ? labels["here"] : nil)
                    .fixedSize(horizontal: false, vertical: true)
                    .onGeometryChange(for: CGFloat.self) { $0.size.height } action: { measured in
                        let rounded = ceil(measured)
                        if rounded > cardHeight { cardHeight = rounded }
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 4)
                    .frame(maxHeight: .infinity, alignment: .bottom)
                    .tag(index)
            }
        }
        .tabViewStyle(.page(indexDisplayMode: .never))
        .frame(height: max(minimumHeight, cardHeight + 8))
        .onChange(of: dynamicTypeSize) { _, _ in cardHeight = 0 }
        .task(id: shops.map(\.id)) {
            initialized = false
            recentering = false
            cardHeight = 0
            guard !shops.isEmpty else { return }
            page = (shops.count > 1 ? shops.count : 0) + (shops.firstIndex { $0.id == selectedId } ?? 0)
            await Task.yield()
            if !Task.isCancelled { initialized = true }
        }
        .onChange(of: page) { _, newPage in
            guard initialized, !shops.isEmpty else { return }
            if recentering { recentering = false; return }
            let shop = shops[newPage % shops.count]
            if shop.id != selectedId { actions.call("carousel", shop.id) }
        }
        .task(id: shops.map(\.id) + [String(page)]) {
            guard initialized, shops.count > 1, page < shops.count || page >= shops.count * 2 else { return }
            recentering = true
            var transaction = Transaction()
            transaction.disablesAnimations = true
            withTransaction(transaction) { page = shops.count + page % shops.count }
        }
        .onChange(of: selectedId) { _, id in
            guard let index = shops.firstIndex(where: { $0.id == id }), page % shops.count != index else { return }
            withAnimation { page = (shops.count > 1 ? shops.count : 0) + index }
        }
    }
}

extension View {
    @ViewBuilder
    func discoveryGlass<S: Shape>(in shape: S) -> some View {
        if #available(iOS 26.0, *) {
            self.glassEffect(.regular.interactive(), in: shape)
        } else {
            self.background(.regularMaterial, in: shape)
        }
    }
}


#Preview("Discovery map light") {
    DiscoveryMapControls(state: discoveryPreviewState(expanded: true), actions: DiscoveryNativeActions(),
        headerHeight: 100).background(CoffeePeekNativeStyle.border).preferredColorScheme(.light)
}

#Preview("Discovery map dark") {
    DiscoveryMapControls(state: discoveryPreviewState(expanded: true), actions: DiscoveryNativeActions(),
        headerHeight: 100).background(CoffeePeekNativeStyle.border).preferredColorScheme(.dark)
}

#Preview("Check-in map light") {
    DiscoveryMapControls(state: discoveryPreviewState(picker: true, expanded: true), actions: DiscoveryNativeActions(),
        headerHeight: 100).background(CoffeePeekNativeStyle.border).preferredColorScheme(.light)
}

#Preview("Check-in map dark") {
    DiscoveryMapControls(state: discoveryPreviewState(picker: true, expanded: true), actions: DiscoveryNativeActions(),
        headerHeight: 100).background(CoffeePeekNativeStyle.border).preferredColorScheme(.dark)
}

struct DiscoveryChipArtwork: View {
    let id: String
    var size: CGFloat = 18

    var body: some View {
        if let image = CoffeePeekMapArtwork.discoveryChip(id: id, side: size) {
            Image(uiImage: image).renderingMode(.template).resizable().scaledToFit()
                .frame(width: size, height: size).accessibilityHidden(true)
        }
    }
}

@MainActor
private func discoveryChipArtworkPreview() -> some View {
    HStack(spacing: 16) {
        ForEach(["nearby", "open-only", "new", "visited", "favorites", "Specialty", "CoffeeBar", "Cafe"], id: \.self) {
            DiscoveryChipArtwork(id: $0)
        }
    }.padding().foregroundStyle(CoffeePeekNativeStyle.foreground).background(CoffeePeekNativeStyle.surface)
}
#Preview("Discovery chip artwork light") { discoveryChipArtworkPreview().preferredColorScheme(.light) }
#Preview("Discovery chip artwork dark") { discoveryChipArtworkPreview().preferredColorScheme(.dark) }
