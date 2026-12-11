import ComposeApp
import SwiftUI

struct DiscoveryMapControls: View {
    let state: IosDiscoveryState
    let actions: DiscoveryNativeActions
    let headerHeight: CGFloat
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    private func text(_ key: String) -> String { state.labels[key] ?? "" }

    var body: some View {
        GeometryReader { geometry in
            let centeredZoom = geometry.size.height >= 740
                && !dynamicTypeSize.isAccessibilitySize && !state.showSuggestions
            controls(centeredZoom: centeredZoom)
                .overlay(alignment: .trailing) {
                    if centeredZoom { zoomControls.padding(.trailing, 16) }
                }
        }
    }

    private func controls(centeredZoom: Bool) -> some View {
        VStack(spacing: 12) {
            if state.truncated { notice(text("truncated")) }
            if state.viewportFailed && state.mapShops.isEmpty {
                VStack(spacing: 6) {
                    Text(text("map-failed"))
                    Button(text("retry")) { actions.call("retry-map") }
                }.padding(12).background(.regularMaterial, in: RoundedRectangle(cornerRadius: 16))
            }
            if state.showSuggestions { suggestions }
            Spacer(minLength: 8)
            mapActions(centeredZoom: centeredZoom)
            selection
        }
        .padding(.top, headerHeight)
        .padding(.bottom, CGFloat(state.bottomClearance) + 12)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }

    private var zoomControls: some View {
        VStack(spacing: 8) {
            control("plus", label: text("zoom-in"), action: "zoom-in")
            control("minus", label: text("zoom-out"), action: "zoom-out")
        }
    }

    private func mapActions(centeredZoom: Bool) -> some View {
        VStack(spacing: 8) {
            if !centeredZoom { zoomControls }
            control("flame", label: text(state.heatmapVisible ? "heatmap-hide" : "heatmap"),
                action: "heatmap", selected: state.heatmapVisible)
                .overlay {
                    if state.heatmapLoading {
                        CoffeePeekNativeLoader(label: text("loading"), size: 22).allowsHitTesting(false)
                    }
                }
            control("square.3.layers.3d", label: text(state.zonesVisible ? "zones-hide" : "zones-show"),
                action: "zones", selected: state.zonesVisible)
            control("location", label: text("location"), action: "location")
        }
        .frame(maxWidth: .infinity, alignment: .trailing)
        .padding(.horizontal, 16)
    }

    private var suggestions: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 0) {
                if state.searchLoading { CoffeePeekNativeLoader(label: text("loading")).padding(12) }
                if state.searchFailed { Text(text("map-search-failed")).padding(12) }
                if !state.searchLoading && !state.searchFailed && state.suggestions.isEmpty {
                    Text(text("map-search-empty")).padding(12)
                }
                ForEach(state.suggestions, id: \.id) { shop in
                    Button { actions.call("suggestion", shop.id) } label: {
                        VStack(alignment: .leading, spacing: 4) {
                            Text(shop.title).font(CoffeePeekNativeStyle.font(15, weight: "SemiBold"))
                            if let address = shop.address { Text(address).foregroundStyle(CoffeePeekNativeStyle.secondary) }
                        }.frame(maxWidth: .infinity, alignment: .leading).padding(12)
                    }.buttonStyle(.plain)
                }
            }
        }
        .frame(maxHeight: 220).background(.regularMaterial, in: RoundedRectangle(cornerRadius: 20))
        .padding(.horizontal, 16)
    }

    @ViewBuilder private var selection: some View {
        if let selectedZone = state.selectedZone {
            VStack(alignment: .leading, spacing: 8) {
                HStack {
                    Text(selectedZone.title).font(CoffeePeekNativeStyle.font(18, weight: "SemiBold"))
                    Spacer()
                    control("xmark", label: text("zone-close"), action: "zone-close")
                }
                if let description = selectedZone.summary, !description.isEmpty { Text(description) }
                Button { actions.call("zone-shops") } label: {
                    Text(text("zone-shops") + " (\(selectedZone.count))")
                }
            }.padding(16).background(.regularMaterial, in: RoundedRectangle(cornerRadius: 24)).padding(.horizontal, 16)
        } else if !state.mapShops.isEmpty {
            DiscoveryMapCarousel(shops: state.mapShops, selectedId: state.selectedShopId,
                labels: state.labels, actions: actions).id(state.mapShops.map(\.id))
        }
    }

    private func notice(_ message: String) -> some View {
        Text(message).font(CoffeePeekNativeStyle.font(12)).padding(10)
            .background(.regularMaterial, in: RoundedRectangle(cornerRadius: 12)).padding(.horizontal, 16)
    }

    private func control(_ symbol: String, label: String, action: String, selected: Bool = false) -> some View {
        Button { actions.call(action) } label: {
            Image(systemName: symbol).font(.system(size: 20))
                .foregroundStyle(selected ? CoffeePeekNativeStyle.accent : CoffeePeekNativeStyle.foreground)
                .frame(width: 48, height: 48).discoveryGlass(in: Circle(), selected: selected)
        }.buttonStyle(.plain).accessibilityLabel(label).accessibilityAddTraits(selected ? .isSelected : [])
    }
}

private struct DiscoveryMapCarousel: View {
    let shops: [IosDiscoveryShop]
    let selectedId: String?
    let labels: [String: String]
    let actions: DiscoveryNativeActions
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
                    action: shop.id == selectedId ? "map-open" : "map-select")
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
    func discoveryGlass<S: Shape>(in shape: S, selected: Bool = false) -> some View {
        if #available(iOS 26.0, *) {
            let glass: Glass = selected ? .regular.tint(CoffeePeekNativeStyle.accent.opacity(0.45)) : .regular
            self.glassEffect(glass.interactive(), in: shape)
        } else {
            self.background(.regularMaterial, in: shape)
                .overlay { if selected { shape.stroke(CoffeePeekNativeStyle.accent, lineWidth: 1).allowsHitTesting(false) } }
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
