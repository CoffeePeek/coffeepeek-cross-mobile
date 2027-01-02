import ComposeApp
import SwiftUI
import UIKit

struct DiscoveryNativeScreen: View {
    let state: IosDiscoveryState
    let actions: DiscoveryNativeActions
    let map: AnyView
    let roasters: (Bool) -> AnyView
    var roasterSource: IosRoasterDiscovery? = nil
    var editorialCatalog: IosEditorialCollections? = nil
    @FocusState private var queryFocused: Bool
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var resultsFrame: CGRect = .zero
    @State private var headerHeight: CGFloat = 0
    @State private var tailVisible = false
    @GestureState private var listDragging = false
    @State private var exposed: Set<String> = []
    @ScaledMetric(relativeTo: .body) private var searchControlHeight: CGFloat = 48

    private func text(_ key: String) -> String { state.labels[key] ?? "" }

    var body: some View {
        GeometryReader { geometry in
            ZStack {
                screen(in: geometry.size).opacity(state.editorialExpanded ? 0 : 1)
                    .allowsHitTesting(!state.editorialExpanded).accessibilityHidden(state.editorialExpanded)
                if state.editorialExpanded, let source = editorialCatalog {
                    EditorialCollectionsInlineHost(source: source, bottomClearance: CGFloat(state.bottomClearance))
                        .id(ObjectIdentifier(source)).transition(catalogueTransition)
                }
            }.animation(modeAnimation, value: state.editorialExpanded)
        }
        .font(CoffeePeekNativeStyle.font(.callout))
        .background(CoffeePeekNativeStyle.background)
        .foregroundStyle(CoffeePeekNativeStyle.foreground)
        .tint(CoffeePeekNativeStyle.accent)
        .allowsHitTesting(state.active)
        .onChange(of: listDragging) { _, dragging in actions.call(dragging ? "scroll-start" : "scroll-end") }
        .onChange(of: state.mapExpanded) { _, _ in queryFocused = false }
        .onChange(of: state.roastersExpanded) { _, _ in queryFocused = false }
        .onChange(of: state.editorialExpanded) { _, expanded in if expanded { queryFocused = false } }
        .accessibilityAction(.escape) { dismiss() }
        .onAppear { for feature in exposed { actions.visible(feature, true) } }
        .onDisappear { for feature in exposed { actions.visible(feature, false) } }
        .alert(text("location"), isPresented: Binding(
            get: { !state.roastersExpanded && state.settingsNeeded && state.locationNotice != nil },
            set: { if !$0 { actions.call("dismiss-location") } }
        )) {
            Button(text("settings")) { actions.call("settings") }
            Button(text("dismiss"), role: .cancel) { actions.call("dismiss-location") }
        } message: {
            Text(state.locationNotice ?? "")
        }
    }

    private var modeAnimation: Animation? { reduceMotion ? nil : .smooth(duration: 0.5, extraBounce: 0) }
    private var mapAnimation: Animation? { modeAnimation }
    private var catalogueTransition: AnyTransition {
        reduceMotion ? .identity : .asymmetric(
            insertion: .offset(y: DiscoveryMapLayout.previewTravel), removal: .identity)
    }
    private var catalogueRowsTransition: AnyTransition {
        reduceMotion ? .identity : .asymmetric(insertion: .opacity, removal: .identity)
    }
    private var headerTransition: AnyTransition {
        reduceMotion ? .identity : .move(edge: .top).combined(with: .opacity)
    }
    private var bottomTransition: AnyTransition {
        reduceMotion ? .identity : .move(edge: .bottom)
    }
    private var showsLanding: Bool { state.landing && !state.picker }
    private var hasQueryText: Bool { !state.query.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
    private var showsMapPreview: Bool { showsLanding && !state.roastersExpanded }
    private var showsQuickFilterDivider: Bool { !state.mapExpanded && !state.picker && !state.roastersExpanded }
    private var pickerListAnimation: Animation? { state.picker && !reduceMotion ? .easeInOut(duration: 0.18) : nil }
    private var pickerShopIds: [String] { (state.recent + state.shops).map(\.id) }
    private var acceptedPickerCriteria: DiscoveryPickerResultCriteria {
        DiscoveryPickerResultCriteria(query: state.pickerResultQuery, nearby: state.pickerResultNearby)
    }
    private let mapPreviewHeight = DiscoveryMapLayout.previewHeight

    private func screen(in size: CGSize) -> some View {
        ZStack(alignment: .top) {
            catalogueLayer(in: size)
                .overlayPreferenceValue(DiscoveryMapAnchors.self) { anchors in mapLayer(anchors) }
            if state.mapExpanded { expandedMap.transition(bottomTransition) }
            header.onGeometryChange(for: CGFloat.self) { $0.size.height } action: { next in
                // Geometry already follows the header's animation; do not restart it for each measured frame.
                withTransaction(Transaction(animation: nil)) { headerHeight = next }
            }
            if showsContinueCheckIn { continueCheckIn.transition(bottomTransition) }
            notices
        }
        .frame(width: size.width, height: size.height, alignment: .top)
        .animation(mapAnimation, value: state.mapExpanded)
        .animation(modeAnimation, value: state.roastersExpanded)
        .coordinateSpace(name: "discovery")
        .onPreferenceChange(DiscoveryResultsFrame.self) { resultsFrame = $0 }
        .onPreferenceChange(DiscoveryExposureFrames.self) { frames in updateExposure(frames, size: size) }
    }

    private func catalogueLayer(in size: CGSize) -> some View {
        VStack(spacing: 0) {
            Color.clear.frame(height: headerHeight).accessibilityHidden(true)
            ZStack(alignment: .top) {
                results(catalogueOffset: state.mapExpanded ? size.height : 0).simultaneousGesture(listDrag)
                    .opacity(state.roastersExpanded ? 0 : 1)
                    .animation(nil, value: state.roastersExpanded)
                    .allowsHitTesting(!state.mapExpanded && !state.roastersExpanded)
                    .accessibilityHidden(state.mapExpanded || state.roastersExpanded)
                if state.roastersExpanded {
                    roasters(true)
                        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
                        .transition(catalogueTransition)
                }
            }
            .clipped()
        }
    }

    private var header: some View {
        VStack(spacing: 8) {
            if state.picker && !state.mapExpanded { pickerHeader.transition(headerTransition) }
            searchHeader(expanded: state.mapExpanded)
            if !state.picker && !state.roastersExpanded {
                chips.transition(headerTransition)
            }
        }
        .padding(.top, state.picker && !state.mapExpanded ? 0 : 12)
        .padding(.bottom, 8)
        .background { CoffeePeekNativeStyle.background.opacity(state.mapExpanded ? 0 : 1) }
        .overlay(alignment: .bottom) {
            if showsQuickFilterDivider {
                Rectangle().fill(CoffeePeekNativeStyle.border.opacity(0.7))
                    .frame(height: 1).allowsHitTesting(false).accessibilityHidden(true)
            }
        }
    }

    private func updateExposure(_ frames: [String: DiscoveryExposureFrame], size: CGSize) {
        if !state.mapExpanded && !state.roastersExpanded { actions.call("scroll") }
        let viewport = CGRect(origin: .zero, size: size)
        let eligible = frames.filter { id, _ in
            if state.roastersExpanded { return false }
            let onMap = id == "map-full" || id == "search-map" || id == "filters-map"
            return state.mapExpanded == onMap
        }
        let visible = Set(eligible.values.filter { frame in
            let area = frame.rect.width * frame.rect.height
            let clip = frame.feature == "map" && !state.mapExpanded
                ? discoveryMapClipFrame(viewport: size, results: resultsFrame, expanded: false)
                : viewport
            let intersection = frame.rect.intersection(clip)
            return area > 0 && !intersection.isNull && intersection.width * intersection.height / area >= 0.1
        }.map(\.feature))
        for feature in exposed.subtracting(visible) { actions.visible(feature, false) }
        for feature in visible.subtracting(exposed) { actions.visible(feature, true) }
        exposed = visible
    }

    private var pickerHeader: some View {
        CoffeePeekNativeNavigationHeader(title: text("title"), backLabel: text("back"), back: { actions.call("back") })
            .accessibilityAction(named: Text(text("close"))) { actions.call("close") }
    }

    private var listDrag: some Gesture {
        DragGesture(minimumDistance: 1).updating($listDragging) { _, dragging, _ in dragging = true }
    }

    private func searchHeader(expanded: Bool) -> some View {
        let showsCancel = expanded || state.roastersExpanded || (!state.picker && (!state.landing || queryFocused))
        return HStack(spacing: 8) {
            if showsCancel {
                icon(!state.picker && (expanded || queryFocused) ? "xmark" : "chevron.left",
                     label: text(state.picker ? "back-to-list" : expanded ? "collapse-map" : "cancel"), glass: true) {
                    queryFocused = false
                    dismiss()
                }
                .transition(reduceMotion ? .identity : .offset(x: -12).combined(with: .opacity))
            }
            searchField(expanded: expanded)
            if state.picker && !expanded { mapButton.transition(.opacity) }
            if !state.picker && !state.roastersExpanded { filterButton(expanded: expanded).transition(.opacity) }
        }.padding(.horizontal, 16)
            .animation(modeAnimation, value: showsCancel)
    }

    private var mapButton: some View {
        Button {
            queryFocused = false
            actions.call("map")
        } label: {
            Image(systemName: "map").font(.system(size: 20)).foregroundStyle(CoffeePeekNativeStyle.onAccent)
                .frame(width: searchControlHeight, height: searchControlHeight)
                .background(CoffeePeekNativeStyle.accent, in: Circle())
        }.buttonStyle(.plain).accessibilityLabel(text("map"))
    }

    private func searchField(expanded: Bool) -> some View {
        HStack(spacing: 8) {
            Image(systemName: "magnifyingglass")
                .foregroundStyle(CoffeePeekNativeStyle.secondary).accessibilityHidden(true)
            searchInput
            if !state.query.isEmpty { clearSearch }
        }
        .padding(.horizontal, 12).frame(height: searchControlHeight)
        .background {
            if expanded {
                Color.clear.discoveryGlass(in: Capsule())
            } else {
                Capsule().fill(CoffeePeekNativeStyle.surface)
                    .overlay { Capsule().strokeBorder(CoffeePeekNativeStyle.border, lineWidth: 1) }
            }
        }
        .discoveryExposure("search", id: expanded ? "search-map" : "search-list")
        .roasterExposure("search", source: state.roastersExpanded ? roasterSource : nil)
    }

    private var searchPlaceholder: String {
        guard state.roastersExpanded, let source = roasterSource else { return text("search") }
        return OwnProfileStrings(languageTag: source.languageTag(), table: "NativeRoaster")["roaster_search_placeholder"]
    }

    private var searchInput: some View {
        TextField(searchPlaceholder, text: Binding(get: { state.query }, set: { actions.query($0) }))
            .textInputAutocapitalization(.never).autocorrectionDisabled().submitLabel(.search)
            .focused($queryFocused).onSubmit { queryFocused = false }
            .onChange(of: queryFocused) { _, focused in
                if focused && !state.roastersExpanded { actions.call("activate") }
            }
    }

    private var clearSearch: some View {
        Button { actions.query("") } label: { Image(systemName: "xmark.circle.fill") }
            .foregroundStyle(CoffeePeekNativeStyle.secondary).accessibilityLabel(text("clear"))
    }

    private func filterButton(expanded: Bool) -> some View {
        icon("slider.horizontal.3", label: text("filters"), glass: true) {
            queryFocused = false
            actions.call("filters")
        }
            .overlay(alignment: .topTrailing) { filterBadge }
            .discoveryExposure("filters", id: expanded ? "filters-map" : "filters-list")
    }

    @ViewBuilder private var filterBadge: some View {
        if state.activeFilterCount > 0 {
            Text(String(state.activeFilterCount)).font(CoffeePeekNativeStyle.font(.small, weight: "Bold"))
                .foregroundStyle(CoffeePeekNativeStyle.onAccent).padding(4).background(CoffeePeekNativeStyle.accent, in: Circle())
        }
    }

    private var chips: some View { DiscoveryQuickFilterRow(chips: state.chips, actions: actions, placesFirst: state.mapExpanded) }

    private func results(catalogueOffset: CGFloat) -> some View {
        ScrollViewReader { proxy in
            ScrollView {
                resultRows(catalogueOffset: catalogueOffset)
                    .coffeePeekRefreshable(isRefreshing: state.refreshing, label: text("loading")) { actions.call("refresh") }
            }
            .scrollDismissesKeyboard(.interactively)
            .clipped()
            .transformAnchorPreference(key: DiscoveryMapAnchors.self, value: .bounds) { value, anchor in
                value.results = anchor
            }
            .background {
                GeometryReader { geometry in
                    Color.clear.preference(key: DiscoveryResultsFrame.self, value: geometry.frame(in: .named("discovery")))
                }
            }
            .onChange(of: state.scrollRevision) { _, _ in
                queryFocused = false
                resetCatalogScroll(proxy)
            }
            .onChange(of: state.query) { _, _ in
                if !state.picker { resetCatalogScroll(proxy) }
            }
            .onChange(of: acceptedPickerCriteria) { _, _ in
                if state.picker { withAnimation(pickerListAnimation) { proxy.scrollTo("discovery-top", anchor: .top) } }
            }
            .onChange(of: showsLanding) { _, _ in
                resetCatalogScroll(proxy)
            }
        }
    }

    private func resetCatalogScroll(_ proxy: ScrollViewProxy) {
        // Catalog entry/exit owns the motion; a second animated scroll retains the old long list.
        withTransaction(Transaction(animation: nil)) { proxy.scrollTo("discovery-top", anchor: .top) }
    }

    private func resultRows(catalogueOffset: CGFloat) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            Color.clear.frame(height: 0).id("discovery-top")
            if state.refreshing && !state.picker {
                CoffeePeekNativeLoader(label: text("loading")).frame(maxWidth: .infinity).padding(.bottom, 16)
            }
            mapPreview.padding(.vertical, showsMapPreview ? DiscoveryMapLayout.previewSpacing : 0)
            catalogueRows(offset: catalogueOffset)
        }
        .padding(.bottom, CGFloat(state.bottomClearance) + (showsContinueCheckIn ? 72 : 20))
        .animation(modeAnimation, value: showsMapPreview)
    }

    @ViewBuilder private func catalogueRows(offset: CGFloat) -> some View {
        if state.picker {
            catalogueContent.offset(y: offset)
                .animation(pickerListAnimation, value: pickerShopIds)
                .animation(pickerListAnimation, value: state.recent.isEmpty)
        } else { catalogueContent.offset(y: offset) }
    }

    private var catalogueContent: some View {
        ZStack(alignment: .topLeading) {
            if showsLanding {
                LazyVStack(alignment: .leading, spacing: 16) { landingContent }
                    .transition(catalogueRowsTransition)
            } else {
                LazyVStack(alignment: .leading, spacing: state.picker ? 12 : 16) { listContent }
                    .padding(.top, state.picker ? 16 : 0)
                    .transition(catalogueRowsTransition)
            }
        }
        .animation(modeAnimation, value: showsLanding)
    }

    private var landingContent: some View {
        Group {
            if let editorial = state.editorial, !state.picker && !state.mapExpanded && !state.roastersExpanded {
                EditorialCollectionsFeed(state: editorial, actions: actions)
                    .opacity(editorial.active ? 1 : 0).allowsHitTesting(editorial.active).accessibilityHidden(!editorial.active)
                    .transition(.opacity)
            }
            section(text("shops"), action: "activate")
                .discoveryExposure("shops", id: "shops-heading")
            if state.loading && state.shops.isEmpty && state.recent.isEmpty {
                shopSkeleton.transition(.opacity)
            } else {
                searchStatus
            }
            if !state.shops.isEmpty { shopCarousel.transition(.opacity) }
            if state.shops.isEmpty && state.canSuggestShop { contribution.transition(.opacity) }
            roasterPreview
        }
        .animation(reduceMotion ? nil : .easeOut(duration: 0.22), value: state.shops.isEmpty)
        .animation(reduceMotion ? nil : .easeOut(duration: 0.22), value: state.editorial != nil)
    }

    private var mapPreview: some View {
        Button {
            queryFocused = false
            actions.call("map")
        } label: {
            Color.clear.frame(height: showsMapPreview ? mapPreviewHeight : 0)
                .contentShape(RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusCard))
        }
        .buttonStyle(.plain)
        .accessibilityLabel(text("map"))
        .padding(.horizontal, 16)
        .allowsHitTesting(showsMapPreview && !state.mapExpanded)
        .accessibilityHidden(!showsMapPreview || state.mapExpanded)
        .anchorPreference(key: DiscoveryMapAnchors.self, value: .bounds) { DiscoveryMapAnchors.Value(preview: $0) }
        .discoveryExposure("map", id: "map-preview")
    }

    private func mapLayer(_ anchors: DiscoveryMapAnchors.Value) -> some View {
        GeometryReader { geometry in
            let preview = anchors.preview.map { geometry[$0] } ?? .zero
            let results = anchors.results.map { geometry[$0] } ?? .zero
            let slot = CGRect(x: preview.minX, y: preview.minY, width: preview.width, height: mapPreviewHeight)
            let frame = discoveryMapLayoutFrame(viewport: geometry.size, preview: slot, expanded: state.mapExpanded,
                previewVisible: showsMapPreview, resultsTop: results.minY)
            let clip = discoveryMapClipFrame(viewport: geometry.size, results: results, expanded: state.mapExpanded)
            let target = frame ?? CGRect(x: 0, y: 0, width: 1, height: 1)
            map.background(CoffeePeekNativeStyle.surface)
                .overlay(alignment: .topTrailing) { expandIcon }
                .frame(width: target.width, height: target.height)
                .clipShape(RoundedRectangle(cornerRadius: state.mapExpanded ? 0 : CoffeePeekTokens.radiusCard))
                .position(x: target.midX, y: target.midY)
                .mask(alignment: .topLeading) {
                    Rectangle().frame(width: clip.width, height: clip.height).offset(x: clip.minX, y: clip.minY)
                }
                .opacity(frame != nil ? 1 : 0)
        }
        .ignoresSafeArea(.container, edges: .vertical)
        .allowsHitTesting(state.mapExpanded)
        .accessibilityHidden(!state.mapExpanded)
        .animation(modeAnimation, value: showsMapPreview)
    }

    @ViewBuilder private var expandIcon: some View {
        if showsMapPreview && !state.mapExpanded {
            Image(systemName: "arrow.up.left.and.arrow.down.right").font(.system(size: 17, weight: .semibold))
                .frame(width: 44, height: 44).discoveryGlass(in: Circle()).padding(8)
                .accessibilityHidden(true)
        }
    }

    @ViewBuilder private var listContent: some View {
        if state.showRoasterResults {
            roasterPreview
            section(text("shops"), action: nil)
        }
        if !state.recent.isEmpty {
            section(text("recent"), action: nil)
        }
        if !state.picker && state.emptyReason != nil && state.shops.isEmpty {
            emptySearchContent
        } else {
            ForEach(state.recent, id: \.id) { shop in shopRow(shop) }
            if let heading = state.pickerHeading { pickerShopsHeading(text(heading)) }
            ForEach(state.shops, id: \.id) { shop in shopRow(shop) }
            searchStatus
            pagination
            if state.canSuggestShop { contribution }
        }
    }

    private func pickerShopsHeading(_ title: String) -> some View {
        HStack(spacing: 8) {
            Text(title).font(CoffeePeekNativeStyle.font(.callout, weight: "SemiBold"))
                .foregroundStyle(CoffeePeekNativeStyle.secondary).accessibilityAddTraits(.isHeader)
                .frame(maxWidth: .infinity, alignment: .leading)
            if state.pickerOffersNearest {
                Button(text("show-nearest")) { actions.call("nearby") }
                    .font(CoffeePeekNativeStyle.font(.callout, weight: "Medium")).frame(minHeight: 44)
                    .buttonStyle(.plain).foregroundStyle(CoffeePeekNativeStyle.secondaryAccent)
            }
        }.padding(.horizontal, 16)
    }

    private var roasterPreview: some View {
        Group {
            section(text("roasters"), action: "roasters")
            roasters(false)
        }
    }

    private var showsContinueCheckIn: Bool {
        state.continueCheckIn && state.active && !state.mapExpanded && !state.roastersExpanded && !queryFocused
    }

    private var continueCheckIn: some View {
        Button { actions.call("continue") } label: {
            Text(text("continue"))
                .font(CoffeePeekNativeStyle.font(.callout, weight: "SemiBold"))
                .multilineTextAlignment(.center)
                .padding(.horizontal, 16)
                .frame(minHeight: 44)
                .background(CoffeePeekNativeStyle.accent, in: Capsule())
                .foregroundStyle(CoffeePeekNativeStyle.onAccent)
        }
        .buttonStyle(.plain)
        .padding(.horizontal, 16)
        .padding(.bottom, CGFloat(state.bottomClearance) + 8)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomTrailing)
        .ignoresSafeArea(.container, edges: .bottom)
    }

    private var shopCarousel: some View {
        ScrollView(.horizontal) {
            HStack(alignment: .top, spacing: 12) {
                ForEach(Array(state.shops.prefix(8)), id: \.id) { shop in
                    DiscoveryShopCard(shop: shop, picker: false, compact: false, labels: state.labels, actions: actions, catalogDetails: false)
                        .frame(width: 280)
                }
            }.padding(.horizontal, 16)
        }.scrollIndicators(.hidden)
    }

    private var shopSkeleton: some View {
        HStack(alignment: .top, spacing: 12) {
            ForEach(0..<2) { _ in DiscoveryShopCardSkeleton().frame(width: 280) }
        }.padding(.horizontal, 16).frame(minWidth: 0, maxWidth: .infinity, alignment: .leading).clipped()
            .accessibilityElement(children: .ignore).accessibilityLabel(text("loading"))
    }

    private func shopRow(_ shop: IosDiscoveryShop) -> some View {
        DiscoveryShopCard(shop: shop, picker: state.picker, compact: state.picker, labels: state.labels, actions: actions)
            .padding(.horizontal, 16)
            .transition(state.picker && !reduceMotion ? .opacity : .identity)
    }

    @ViewBuilder private var searchStatus: some View {
        if state.loading && state.shops.isEmpty && state.recent.isEmpty {
            CoffeePeekNativeLoader(label: text("loading")).frame(maxWidth: .infinity).padding(20)
        } else if state.failed {
            feedback(text(state.shops.isEmpty ? "failed" : "refresh-failed"), action: "refresh", label: text("retry"))
        } else if state.picker && state.emptyReason != nil && state.shops.isEmpty && state.recent.isEmpty {
            Text(text("empty")).foregroundStyle(CoffeePeekNativeStyle.secondary).padding(.horizontal, 16)
        }
    }

    private var pagination: some View {
        VStack(spacing: 8) {
            if state.loadingMore { CoffeePeekNativeLoader(label: text("loading")) }
            if state.loadMoreFailed { feedback(text("more-failed"), action: "retry-more", label: text("retry")) }
            Color.clear.frame(height: 1).onAppear { tailVisible = true; loadMore() }
                .onDisappear { tailVisible = false }
        }
        .onChange(of: state.canLoadMore) { _, _ in loadMore() }
        .onChange(of: state.shops.count) { _, _ in loadMore() }
        .onChange(of: state.mapExpanded) { _, _ in loadMore() }
        .onChange(of: state.active) { _, _ in loadMore() }
    }

    private var contribution: some View {
        contributionCards.padding(.horizontal, 16)
    }

    private var contributionCards: some View {
        VStack(spacing: 12) {
            DiscoveryCatalogSuggestionCard(title: text("add-title"), description: text("add-body"), actionLabel: text("add")) {
                queryFocused = false
                actions.call("add")
            }
            if state.canSuggestRoaster {
                DiscoveryCatalogSuggestionCard(title: text("add-roaster-title"), description: text("add-roaster-body"),
                    actionLabel: text("add-roaster")) {
                    queryFocused = false
                    actions.call("add-roaster")
                }
            }
        }
    }

    private var emptySearchContent: some View {
        VStack(alignment: .leading, spacing: 12) {
            if !state.allResultsEmpty { emptySearchRecovery }
            contributionCards
        }
        .padding(.horizontal, 16).padding(.vertical, 24).padding(.top, 16)
    }

    private var emptySearchRecovery: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(text("empty-title-\(state.emptyReason ?? "Catalog")"))
                .font(CoffeePeekNativeStyle.font(.title3)).accessibilityAddTraits(.isHeader)
            Text(text("empty-\(state.emptyReason ?? "Catalog")"))
                .font(CoffeePeekNativeStyle.font(.body)).foregroundStyle(CoffeePeekNativeStyle.secondary)
            if state.emptyReason == "Filters" {
                CoffeePeekNativeActionButton(title: text("reset")) { actions.call("reset") }
                if hasQueryText { editQueryButton(primary: false) }
            } else if hasQueryText { editQueryButton(primary: true) }
        }
    }

    @ViewBuilder private func editQueryButton(primary: Bool) -> some View {
        if primary {
            CoffeePeekNativeActionButton(title: text("edit-query")) { queryFocused = true }
        } else {
            Button(text("edit-query")) { queryFocused = true }
                .font(CoffeePeekNativeStyle.font(.headline)).frame(minHeight: 48)
                .tint(CoffeePeekNativeStyle.accent)
        }
    }

    private func loadMore() { if tailVisible && state.canLoadMore && state.active && !state.mapExpanded && !state.roastersExpanded { actions.call("more") } }
    private func dismiss() {
        queryFocused = false
        actions.call(state.editorialExpanded ? "editorial-back" : state.roastersExpanded ? "cancel-roasters" : state.mapExpanded ? "map" : state.picker ? "back" : "cancel")
    }

    private func section(_ title: String, action: String?) -> some View {
        HStack {
            Text(title).font(CoffeePeekNativeStyle.font(state.picker ? .callout : .title3, weight: state.picker ? "SemiBold" : nil))
                .foregroundStyle(state.picker ? CoffeePeekNativeStyle.secondary : CoffeePeekNativeStyle.foreground)
                .accessibilityAddTraits(.isHeader)
            Spacer()
            if let action {
                CoffeePeekNativeSeeAllButton(title: text("all"), accessibilityTitle: title) { actions.call(action) }
                    .accessibilityHint(text("show-all"))
            }
        }.padding(.horizontal, 16)
    }

    func feedback(_ message: String, action: String, label: String) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(message).accessibilityAddTraits(.updatesFrequently)
            Button(label) { actions.call(action) }
        }.padding(12).frame(maxWidth: .infinity, alignment: .leading)
            .background(CoffeePeekNativeStyle.surface, in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusBlock)).padding(.horizontal, 16)
    }

    func icon(_ symbol: String, label: String, glass: Bool = false, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            let glyph = Image(systemName: symbol).font(.system(size: 20))
                .frame(width: searchControlHeight, height: searchControlHeight)
            if glass { glyph.discoveryGlass(in: Circle()) }
            else { glyph.background(.regularMaterial, in: Circle()) }
        }.buttonStyle(.plain).accessibilityLabel(label)
    }

    private var expandedMap: some View {
        DiscoveryMapControls(state: state, actions: actions, headerHeight: headerHeight)
            .discoveryExposure("map", id: "map-full")
    }

    @ViewBuilder private var notices: some View {
        if !state.roastersExpanded {
            if let message = state.locationNotice, !state.settingsNeeded {
                VStack {
                    HStack(alignment: .center, spacing: 10) {
                        Image(systemName: "location.slash")
                            .font(.system(size: 15, weight: .semibold))
                            .foregroundStyle(CoffeePeekNativeStyle.secondary)
                            .accessibilityHidden(true)
                        Text(message)
                            .font(CoffeePeekNativeStyle.font(.caption, weight: "Medium"))
                            .foregroundStyle(CoffeePeekNativeStyle.foreground)
                            .frame(maxWidth: .infinity, alignment: .leading)
                        Button { actions.call("dismiss-location") } label: {
                            Image(systemName: "xmark")
                                .font(.system(size: 12, weight: .semibold))
                                .foregroundStyle(CoffeePeekNativeStyle.secondary)
                                .frame(width: 28, height: 28)
                                .contentShape(Circle())
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel(text("dismiss"))
                    }
                    .padding(.leading, 14)
                    .padding(.trailing, 8)
                    .padding(.vertical, 10)
                    .discoveryGlass(in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusBlock))
                    .shadow(color: .black.opacity(0.08), radius: 12, y: 4)
                    .padding(.horizontal, 16)
                    Spacer()
                }
                .padding(.top, headerHeight + 8)
                .transition(headerTransition)
            } else if state.favoriteFailure && !state.mapExpanded {
                VStack {
                    Spacer()
                    feedback(text("favorite-failed"), action: "dismiss-favorite", label: text("dismiss"))
                }
                .padding(.bottom, CGFloat(state.bottomClearance) + 12)
            }
        }
    }
}

/// Native rendering of design-system CoffeePeekCatalogSuggestionCard.
private struct DiscoveryCatalogSuggestionCard: View {
    let title: String
    let description: String
    let actionLabel: String
    let action: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            illustration.frame(width: 132, height: 132).frame(maxWidth: .infinity).accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 8) {
                Text(title).font(CoffeePeekNativeStyle.font(.title3))
                    .foregroundStyle(CoffeePeekNativeStyle.foreground).accessibilityAddTraits(.isHeader)
                Text(description).font(CoffeePeekNativeStyle.font(.body))
                    .foregroundStyle(CoffeePeekNativeStyle.secondary)
            }
            .fixedSize(horizontal: false, vertical: true).padding(.trailing, 20).padding(.top, 12)
            Button(action: action) {
                HStack(spacing: 8) {
                    Image(systemName: "plus").font(.system(size: 20)).accessibilityHidden(true)
                    Text(actionLabel).font(CoffeePeekNativeStyle.font(.headline))
                }
                .padding(.vertical, 8).frame(minHeight: 48).contentShape(Rectangle())
            }
            .buttonStyle(.plain).foregroundStyle(CoffeePeekNativeStyle.secondaryAccent).padding(.top, 8)
        }
        .padding(.horizontal, 16).padding(.vertical, 24).frame(maxWidth: .infinity, alignment: .leading)
        .background(CoffeePeekNativeStyle.surfaceVariant.opacity(0.55), in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusCard))
    }

    @ViewBuilder private var illustration: some View {
        if let image = Self.catalogIllustration { Image(uiImage: image).resizable().scaledToFit() }
        else { Image(systemName: "magnifyingglass").font(.system(size: 56)).foregroundStyle(CoffeePeekNativeStyle.secondaryAccent) }
    }

    private static let catalogIllustration: UIImage? = {
        let resource = "com.coffeepeek.core.designsystem.resources/drawable"
        for prefix in ["compose-resources/composeResources", "compose-resources"] {
            if let url = Bundle.main.url(forResource: "maskot_with_magnifying_glass", withExtension: "png",
                                         subdirectory: "\(prefix)/\(resource)"), let image = UIImage(contentsOfFile: url.path) {
                return image
            }
        }
        return nil
    }()
}

struct DiscoveryQuickFilterRow: View {
    let chips: [IosDiscoveryChip]
    let actions: DiscoveryNativeActions
    /// The map's order: what kind of place comes before the narrower conditions.
    var placesFirst = false
    private static let places: Set = ["favorites", "Specialty", "CoffeeBar", "Cafe"]

    private var ordered: [IosDiscoveryChip] {
        placesFirst ? chips.filter { Self.places.contains($0.id) } + chips.filter { !Self.places.contains($0.id) } : chips
    }

    var body: some View {
        ScrollView(.horizontal) {
            HStack(spacing: 8) {
                ForEach(ordered, id: \.id) { item in
                    DiscoveryQuickFilterChip(title: item.title, id: item.id, selected: item.selected) { actions.call(item.id) }
                }
            }.padding(.horizontal, 16).padding(.vertical, 4)
                // The same row serves the list and the map: the order switches at once instead of chips sliding past each other.
                .animation(nil, value: placesFirst)
        }
        .scrollIndicators(.hidden)
        // Clipping cuts the glass shadow into a grey band with a hard edge over the map.
        .scrollClipDisabled()
    }
}

private struct DiscoveryQuickFilterChip: View {
    let title: String
    let id: String
    let selected: Bool
    var symbol: String? = nil
    var showsDisclosure = false
    let action: () -> Void
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        Button(action: action) {
            styledCaption.frame(minWidth: 48, minHeight: 48).contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(selected ? .isSelected : [])
        .animation(reduceMotion ? nil : .easeInOut(duration: 0.18), value: selected)
    }

    private var caption: some View {
        HStack(spacing: 6) {
            artwork
                .foregroundStyle(selected ? CoffeePeekNativeStyle.onAccent : CoffeePeekNativeStyle.secondaryAccent)
            Text(title)
                .font(CoffeePeekNativeStyle.font(.callout, weight: "Medium"))
                .foregroundStyle(selected ? CoffeePeekNativeStyle.onAccent : CoffeePeekNativeStyle.foreground)
                .lineLimit(showsDisclosure ? 2 : nil)
            if showsDisclosure { Image(systemName: "chevron.down").font(.system(size: 12, weight: .semibold)).accessibilityHidden(true) }
        }
        .fixedSize(horizontal: !showsDisclosure, vertical: false)
        .padding(.horizontal, 12).padding(.vertical, 10)
        .frame(minHeight: 44)
    }

    @ViewBuilder private var artwork: some View {
        if let symbol { Image(systemName: symbol).frame(width: 18, height: 18).accessibilityHidden(true) }
        else { DiscoveryChipArtwork(id: id) }
    }

    @ViewBuilder private var styledCaption: some View {
        if !selected {
            caption.discoveryGlass(in: Capsule())
        } else if #available(iOS 26.0, *) {
            caption.glassEffect(.regular.tint(CoffeePeekNativeStyle.accent).interactive(), in: Capsule())
        } else {
            caption.background(CoffeePeekNativeStyle.accent, in: Capsule())
        }
    }
}

private struct DiscoveryPickerResultCriteria: Equatable {
    let query: String?
    let nearby: Bool
}

private enum DiscoveryMapAnchors: PreferenceKey {
    struct Value {
        var preview: Anchor<CGRect>?
        var results: Anchor<CGRect>?
    }
    static var defaultValue: Value { Value() }
    static func reduce(value: inout Value, nextValue: () -> Value) {
        let next = nextValue()
        value.preview = next.preview ?? value.preview
        value.results = next.results ?? value.results
    }
}

private struct DiscoveryResultsFrame: PreferenceKey {
    static var defaultValue: CGRect { .zero }
    static func reduce(value: inout CGRect, nextValue: () -> CGRect) { value = nextValue() }
}

struct DiscoveryExposureFrame: Equatable {
    let feature: String
    let rect: CGRect
}

struct DiscoveryExposureFrames: PreferenceKey {
    static var defaultValue: [String: DiscoveryExposureFrame] { [:] }
    static func reduce(value: inout [String: DiscoveryExposureFrame], nextValue: () -> [String: DiscoveryExposureFrame]) {
        value.merge(nextValue(), uniquingKeysWith: { _, next in next })
    }
}

extension View {
    func discoveryExposure(_ feature: String, id: String) -> some View {
        background {
            GeometryReader { geometry in
                Color.clear.preference(key: DiscoveryExposureFrames.self,
                    value: [id: DiscoveryExposureFrame(feature: feature, rect: geometry.frame(in: .named("discovery")))])
            }
        }
    }
}


func discoveryPreviewState(picker: Bool = false, expanded: Bool = false, canContinue: Bool = false,
                           pickerNearby: Bool = true, emptyReason: String? = nil,
                           allResultsEmpty: Bool = false, allShops: Bool = false, allRoasters: Bool = false) -> IosDiscoveryState {
    let shop = discoveryPreviewShop()
    return IosDiscoveryState(picker: picker, active: true, query: emptyReason == "Query" || emptyReason == "Filters" ? "coffee" : "",
        landing: !picker && emptyReason == nil && !allShops,
        mapExpanded: expanded, roastersExpanded: allRoasters, showRoasterResults: false, canSuggestRoaster: allResultsEmpty,
        scrollRevision: 0, bottomClearance: picker ? 0 : 84, loading: false, refreshing: false, loadingMore: false,
        canLoadMore: false, failed: false, loadMoreFailed: false, canSuggestShop: emptyReason != nil, emptyReason: emptyReason,
        locationNotice: nil, settingsNeeded: false, favoriteFailure: false, continueCheckIn: canContinue,
        shops: emptyReason != nil ? [] : picker ? discoveryPickerPreviewShops(nearby: pickerNearby)
            : allShops ? discoveryCataloguePreviewShops() : [shop],
        recent: picker && emptyReason == nil ? [discoveryPreviewShop(id: "recent-preview", title: "CoffeePeek", distance: "")] : [],
        mapShops: [shop], selectedShopId: "preview", suggestions: [],
        showSuggestions: false, searchFailed: false, searchLoading: false, selectedZone: nil, viewportFailed: false, truncated: false,
        chips: picker ? [] : discoveryPreviewChips(selected: "open-only"), activeFilterCount: 1,
        labels: ["title": "Where did you have coffee?", "search": "Search coffee shops and roasters…", "recent": "Recent",
            "back": "Back", "back-to-list": "Back to the list", "here": "I was here", "show-nearest": "Show the nearest", "shops": "Coffee shops",
            "roasters": "Roasters", "all": "All", "show-all": "Show all", "open": "OPEN", "new": "New",
            "nearby": "Near you", "map": "Show on the map", "list": "List", "filters": "Filters",
            "continue": "Continue check-in"].merging(discoveryEmptyPreviewLabels) { _, next in next },
        pickerResultQuery: nil, pickerResultNearby: picker && pickerNearby,
        pickerHeading: picker ? (pickerNearby ? "nearby" : "shops") : nil, pickerOffersNearest: picker && !pickerNearby,
        allResultsEmpty: allResultsEmpty, editorial: nil, editorialExpanded: false)
}

private var discoveryEmptyPreviewLabels: [String: String] {
    ["add-title": "Can’t find a coffee shop?",
     "add-body": "Suggest adding it to CoffeePeek — it will appear in the catalog once reviewed.",
     "add": "Add a coffee shop", "add-roaster-title": "Can’t find a roaster?",
     "add-roaster-body": "Suggest adding it to CoffeePeek — it will appear in the catalog once reviewed.",
     "add-roaster": "Add a roaster", "empty-title-Catalog": "No coffee shops yet",
     "empty-Catalog": "There are no coffee shops in the catalog for this city yet.", "empty-title-Query": "No coffee shops found",
     "empty-Query": "Try a different name or check your search.",
     "empty-title-Filters": "No coffee shops match these filters",
     "empty-Filters": "Clear filters or change your search to see more results.",
     "edit-query": "Edit search", "reset": "Reset filters"]
}

func discoveryPendingPreviewShop() -> IosDiscoveryShop {
    IosDiscoveryShop(id: "pending", title: "CoffeePeek Specialty", photoUrl: nil, address: nil, rating: nil, detail: "—",
        distance: "350 m", kind: "Specialty", tags: [], favorite: false, favoriteBusy: false, favoriteLabel: "",
        open: false, isNew: false, hours: nil, decoration: nil, detailsPending: true, photoUrls: [])
}

private func discoveryPreviewShop(id: String = "preview", title: String = "CoffeePeek Specialty",
                                  distance: String = "350 m") -> IosDiscoveryShop {
    IosDiscoveryShop(id: id, title: title, photoUrl: nil,
        address: "12 Quiet Street", rating: "4.8", detail: nil, distance: distance, kind: "Specialty",
        tags: ["V60", "Espresso"], favorite: true, favoriteBusy: false,
        favoriteLabel: "Remove from favorites", open: true, isNew: true, hours: "Open · 09:00 – 22:00", decoration: nil, detailsPending: false, photoUrls: ["preview://1", "preview://2", "preview://3"])
}

private func discoveryPickerPreviewShops(nearby: Bool) -> [IosDiscoveryShop] {
    let first = discoveryPreviewShop()
    let second = discoveryPreviewShop(id: "second", title: "Coffee Room", distance: "500 m")
    let third = discoveryPreviewShop(id: "third", title: "Puffin", distance: "800 m")
    return nearby ? [first, second, third] : [third, first]
}

private func discoveryCataloguePreviewShops() -> [IosDiscoveryShop] {
    (0..<18).map { discoveryPreviewShop(id: "catalogue-\($0)", title: "CoffeePeek \($0 + 1)") }
}

@MainActor
private func discoveryRoasterTransitionPreview(_ expanded: Bool) -> AnyView {
    let cards = (0..<8).map {
        IosRoasterCard(slug: "roaster-\($0)", name: "CoffeePeek \($0 + 1)", photo: nil,
            about: "Coffee every day", shops: 7, products: 21, favorite: false)
    }
    return AnyView(RoasterDiscoveryNativeScreen(state: IosRoasterDiscoveryState(active: true, loading: false,
        failed: false, query: "", bottomClearance: 84, cards: cards, tags: [], messageKey: nil, message: nil),
        search: expanded, strings: OwnProfileStrings(languageTag: "en", table: "NativeRoaster"),
        source: nil, loader: { _, receive in receive(nil); return nil }))
}

private struct DiscoveryInteractionPreview: View {
    var picker = true
    private enum Mode { case landing, shops, roasters, map }
    @State private var nearby = false
    @State private var mode = Mode.landing

    var body: some View {
        DiscoveryNativeScreen(state: discoveryPreviewState(picker: picker, expanded: mode == .map, pickerNearby: nearby,
            allShops: mode == .shops, allRoasters: mode == .roasters),
            actions: DiscoveryNativeActions(perform: { name, _ in perform(name) }),
            map: AnyView(CoffeePeekNativeStyle.border),
            roasters: { expanded in discoveryRoasterTransitionPreview(expanded) })
    }

    private func perform(_ name: String) {
        switch name {
        case "nearby": nearby = true
        case "map": mode = mode == .map ? .landing : .map
        case "activate": mode = .shops
        case "roasters": mode = .roasters
        case "cancel", "cancel-roasters": mode = .landing
        default: break
        }
    }
}

private func discoveryPreviewChips(selected: String) -> [IosDiscoveryChip] {
    [
        ("nearby", "Nearby"), ("open-only", "Open"), ("new", "New"), ("visited", "Visited"),
        ("favorites", "Favorites"), ("Specialty", "Specialty"), ("CoffeeBar", "Coffee shop"), ("Cafe", "Café"),
    ].map { IosDiscoveryChip(id: $0.0, title: $0.1, selected: $0.0 == selected) }
}

@MainActor
private func discoveryQuickFilterChipPreview() -> some View {
    let chips = discoveryPreviewChips(selected: "CoffeeBar")
    return VStack(alignment: .leading, spacing: 4) {
        ForEach([chips.prefix(3), chips.dropFirst(3).prefix(3), chips.suffix(2)], id: \.startIndex) { row in
            HStack(spacing: 8) {
                ForEach(Array(row), id: \.id) { item in
                    DiscoveryQuickFilterChip(title: item.title, id: item.id, selected: item.selected, action: {})
                }
            }
        }
    }
    .padding(16)
    .background(CoffeePeekNativeStyle.background)
}

#Preview("Discovery quick filters light") { discoveryQuickFilterChipPreview().preferredColorScheme(.light) }
#Preview("Discovery quick filters dark") { discoveryQuickFilterChipPreview().preferredColorScheme(.dark) }

@MainActor
private func discoveryScreenPreview(picker: Bool = false, expanded: Bool = false) -> some View {
    DiscoveryNativeScreen(state: discoveryPreviewState(picker: picker, expanded: expanded, canContinue: !picker),
        actions: DiscoveryNativeActions(), map: AnyView(CoffeePeekNativeStyle.border),
        roasters: { _ in AnyView(CoffeePeekPhotoPlaceholder().frame(height: 160)) })
}

#Preview("Discovery light") { discoveryScreenPreview().preferredColorScheme(.light) }
#Preview("Discovery dark") { discoveryScreenPreview().preferredColorScheme(.dark) }
#Preview("Discovery map light") { discoveryScreenPreview(expanded: true).preferredColorScheme(.light) }
#Preview("Discovery map dark") { discoveryScreenPreview(expanded: true).preferredColorScheme(.dark) }
#Preview("Check-in shop picker light") { discoveryScreenPreview(picker: true).preferredColorScheme(.light) }
#Preview("Check-in shop picker dark") { discoveryScreenPreview(picker: true).preferredColorScheme(.dark) }
#Preview("Discovery transitions light") { DiscoveryInteractionPreview(picker: false).preferredColorScheme(.light) }
#Preview("Discovery transitions dark") { DiscoveryInteractionPreview(picker: false).preferredColorScheme(.dark) }
#Preview("Picker transitions light") { DiscoveryInteractionPreview().preferredColorScheme(.light) }
#Preview("Picker transitions dark") { DiscoveryInteractionPreview().preferredColorScheme(.dark) }
#Preview("Picker large text light") {
    DiscoveryInteractionPreview().preferredColorScheme(.light).environment(\.dynamicTypeSize, .accessibility2)
}
#Preview("Picker large text dark") {
    DiscoveryInteractionPreview().preferredColorScheme(.dark).environment(\.dynamicTypeSize, .accessibility2)
}

@MainActor
private func discoveryEmptySearchPreview(_ reason: String = "Query", allResultsEmpty: Bool = true) -> some View {
    DiscoveryNativeScreen(state: discoveryPreviewState(emptyReason: reason, allResultsEmpty: allResultsEmpty),
        actions: DiscoveryNativeActions(), map: AnyView(CoffeePeekNativeStyle.border), roasters: { _ in AnyView(EmptyView()) })
}

#Preview("Empty search light") { discoveryEmptySearchPreview().preferredColorScheme(.light) }
#Preview("Empty search dark") { discoveryEmptySearchPreview().preferredColorScheme(.dark) }
#Preview("Filtered empty search light") { discoveryEmptySearchPreview("Filters", allResultsEmpty: false).preferredColorScheme(.light) }
#Preview("Filtered empty search dark") { discoveryEmptySearchPreview("Filters", allResultsEmpty: false).preferredColorScheme(.dark) }
#Preview("Empty shop results light") { discoveryEmptySearchPreview(allResultsEmpty: false).preferredColorScheme(.light) }
#Preview("Empty shop results dark") { discoveryEmptySearchPreview(allResultsEmpty: false).preferredColorScheme(.dark) }
#Preview("Empty catalog light") { discoveryEmptySearchPreview("Catalog", allResultsEmpty: false).preferredColorScheme(.light) }
#Preview("Empty catalog dark") { discoveryEmptySearchPreview("Catalog", allResultsEmpty: false).preferredColorScheme(.dark) }
#Preview("Empty search small window and large text") {
    discoveryEmptySearchPreview().preferredColorScheme(.dark).environment(\.dynamicTypeSize, .accessibility2)
        .frame(width: 320, height: 480)
}

/// The two editorial cards are independent from shop search and never issue per-card requests.
struct EditorialCollectionsFeed: View {
    let state: IosEditorialCollectionsState
    let actions: DiscoveryNativeActions
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    private let cardWidth: CGFloat = 216
    private let cardRatio: CGFloat = 1.25
    var body: some View {
        if !state.collections.isEmpty || state.loading && !state.failed {
            // The title stays while the covers load, so the shops below never move.
            VStack(alignment: .leading, spacing: 12) {
                heading
                ZStack(alignment: .topLeading) {
                    if state.collections.isEmpty { skeleton.transition(.opacity) } else { cards.transition(.opacity) }
                }.animation(reduceMotion ? nil : .easeOut(duration: 0.22), value: state.collections.isEmpty)
            }.foregroundStyle(CoffeePeekNativeStyle.foreground)
        }
    }

    private var heading: some View {
        HStack(alignment: .firstTextBaseline, spacing: 12) {
            Text(state.labels["editorial-title"] ?? "")
                .font(CoffeePeekNativeStyle.font(.title3))
            Spacer(minLength: 0)
            CoffeePeekNativeSeeAllButton(title: state.labels["all"] ?? "",
                accessibilityTitle: state.labels["editorial-title"]) {
                actions.call("editorial-all")
            }
        }.padding(.horizontal, 16)
    }

    private var cards: some View {
        ScrollView(.horizontal) {
            LazyHStack(spacing: 12) {
                ForEach(state.collections, id: \.slug) { item in
                    EditorialCollectionCard(item: item, actions: actions, action: "editorial-open", aspectRatio: cardRatio)
                        .frame(width: cardWidth)
                }
            }.padding(.horizontal, 16)
        }.scrollIndicators(.hidden)
            .disabled(state.refreshing).discoveryExposure("editorial", id: "editorial-feed")
    }

    private var skeleton: some View {
        HStack(spacing: 12) {
            ForEach(0..<3) { _ in
                RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusBlock).fill(CoffeePeekNativeStyle.surface)
                    .aspectRatio(cardRatio, contentMode: .fit).frame(width: cardWidth)
            }
        }.padding(.horizontal, 16).frame(minWidth: 0, maxWidth: .infinity, alignment: .leading).clipped()
            .accessibilityHidden(true)
    }
}

private struct EditorialCollectionCard: View {
    let item: IosEditorialCollection
    let actions: DiscoveryNativeActions
    var action = "collection"
    var aspectRatio: CGFloat? = nil
    var body: some View {
        Button { actions.call(action, item.slug) } label: {
            CoffeePeekCollectionCard(title: item.title, subtitle: "\(item.geography) · \(item.count)", aspectRatio: aspectRatio) {
                CoffeePeekCardImage(url: item.coverUrl, symbol: nil, loadImage: actions.image)
            }
        }.buttonStyle(.plain).accessibilityElement(children: .ignore).accessibilityLabel(item.accessibility)
            .foregroundStyle(CoffeePeekNativeStyle.foreground)
    }
}

struct EditorialCollectionsNativeScreen: View {
    let state: IosEditorialCollectionsState
    let actions: DiscoveryNativeActions
    var topInset: CGFloat = 0
    var bottomClearance: CGFloat = 0
    @State private var viewport: CGRect = .zero
    @State private var cityPickerShown = false
    var body: some View {
        VStack(spacing: 0) {
            if !state.detailMode { header }
            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    if state.unavailable { unavailable }
                    else if state.loading { CoffeePeekNativeLoader(label: text("editorial-loading")).frame(maxWidth: .infinity).padding(.vertical, 40) }
                    else if state.detailMode { detail }
                    else { catalog }
                    if state.failed { failure }
                    if state.canLoadMore || state.loadMoreFailed { pagination }
                }.padding(.horizontal, state.detailMode ? 0 : 16)
                    .padding(.top, state.detailMode ? 0 : 16).padding(.bottom, bottomClearance + 16)
                    .frame(maxWidth: state.detailMode ? .infinity : 760).frame(maxWidth: .infinity)
            }.onGeometryChange(for: CGRect.self) { $0.frame(in: .global) } action: { viewport = $0 }
        }
        .overlay(alignment: .top) { if state.detailMode && state.detail == nil { photoToolbar } }
        .font(CoffeePeekNativeStyle.font(.body)).foregroundStyle(CoffeePeekNativeStyle.foreground)
        .background(CoffeePeekNativeStyle.background.ignoresSafeArea())
        .accessibilityAction(.escape) { actions.call("back") }
        .sheet(isPresented: $cityPickerShown, onDismiss: { actions.visible("editorial-city-picker", false) }) {
            EditorialCityPickerSheet(state: state, select: { slug in
                actions.call("city", slug)
                cityPickerShown = false
            }, close: { cityPickerShown = false })
                .presentationDetents([.medium, .large]).presentationDragIndicator(.visible)
                .onAppear { actions.visible("editorial-city-picker", true) }
                .onDisappear { actions.visible("editorial-city-picker", false) }
        }
        .onChange(of: state.active) { _, active in if !active { cityPickerShown = false } }
        .alert(text("favorite-error"), isPresented: Binding(get: { state.favoriteFailure }, set: { if !$0 { actions.call("dismiss") } })) {
            Button(text("dismiss")) { actions.call("dismiss") }
        }
    }
    private var header: some View {
        CoffeePeekNativeNavigationHeader(title: text("editorial-title"), backLabel: text("back"), back: { actions.call("back") })
    }
    private var catalog: some View {
        VStack(alignment: .leading, spacing: 16) {
            cityPicker
            if state.collections.isEmpty && !state.failed { message(text("editorial-empty"), symbol: "rectangle.stack") }
            LazyVStack(spacing: 12) {
                ForEach(Array(state.collections.enumerated()), id: \.element.slug) { index, item in
                    EditorialCollectionCard(item: item, actions: actions)
                        .modifier(EditorialCatalogExposure(actions: actions, enabled: index == 0, viewport: viewport))
                }
            }.disabled(state.refreshing)
            if state.refreshing { ProgressView().frame(maxWidth: .infinity).accessibilityLabel(text("refresh")) }
        }
    }
    private var cityPicker: some View {
        DiscoveryQuickFilterChip(title: selectedCity, id: "city", selected: state.citySlug != nil,
            symbol: "mappin", showsDisclosure: true) { cityPickerShown = true }
            .accessibilityLabel(text("city")).accessibilityValue(selectedCity)
    }
    private var selectedCity: String {
        state.cities.first(where: { $0.slug == state.citySlug })?.title ?? text(state.citySlug == nil ? "global" : "city")
    }
    @ViewBuilder private var detail: some View {
        if let item = state.detail {
            detailHero(item)
            if let description = item.descriptionText, !description.isEmpty {
                Text(description).fixedSize(horizontal: false, vertical: true).padding(.horizontal, 16)
            }
            if state.refreshing { ProgressView().accessibilityLabel(text("refresh")) }
            if state.places.isEmpty && !state.failed { message(text("empty-places"), symbol: "cup.and.saucer") }
            LazyVStack(spacing: 16) {
                ForEach(state.places, id: \.shop.id) { place in
                    DiscoveryShopCard(shop: place.shop, picker: false, compact: false, labels: state.labels,
                        actions: actions, showsOpenStatus: place.openKnown, supportingText: place.note, detailsOnPhoto: true)
                }
            }.padding(.horizontal, 16).disabled(state.refreshing)
        }
    }
    private func detailHero(_ item: IosEditorialCollection) -> some View {
        // The cover and its controls form one scroll item; only the loading fallback has a fixed toolbar.
        ZStack(alignment: .top) {
            CoffeePeekCollectionCard(title: item.title, subtitle: "\(item.geography) · \(item.count)",
                aspectRatio: 1.5, prominent: true, bottomCornersOnly: true) {
                CoffeePeekCardImage(url: item.coverUrl, symbol: nil, loadImage: actions.image)
            }
            photoToolbar
        }
    }
    private var photoToolbar: some View {
        HStack {
            photoAction("chevron.left", label: text("back"), action: "back")
            Spacer(minLength: 0)
            if state.detail != nil && !state.unavailable {
                photoAction("square.and.arrow.up", label: text("share"), action: "share").disabled(state.refreshing)
            }
        }.padding(.horizontal, 12).padding(.top, topInset + 8)
    }
    private func photoAction(_ symbol: String, label: String, action: String) -> some View {
        Button { actions.call(action) } label: {
            Image(systemName: symbol).font(.system(size: 20)).frame(width: 48, height: 48).contentShape(Circle())
        }.buttonStyle(.plain).shopDetailGlassCircle().accessibilityLabel(label)
    }
    private var unavailable: some View {
        VStack(spacing: 16) {
            message(text("unavailable"), symbol: "rectangle.slash")
            Text(text("unavailable-message")).multilineTextAlignment(.center).foregroundStyle(CoffeePeekNativeStyle.secondary)
            Button(text("all")) { actions.call("all") }.buttonStyle(CoffeePeekProminentButtonStyle())
        }.padding(.vertical, 32).frame(maxWidth: .infinity)
    }
    private var failure: some View {
        VStack(spacing: 12) {
            Text(text("editorial-error")).multilineTextAlignment(.center)
            Button(text("retry")) { actions.call("refresh") }.buttonStyle(.bordered)
        }.padding(20).frame(maxWidth: .infinity)
    }
    private var pagination: some View {
        VStack(spacing: 12) {
            if state.loadMoreFailed { Text(text("more-failed")).foregroundStyle(CoffeePeekNativeStyle.secondary) }
            if state.loadingMore { ProgressView() }
            else { Button(text(state.loadMoreFailed ? "retry" : "load-more")) { actions.call("more") }.frame(minHeight: 44) }
        }.frame(maxWidth: .infinity)
    }
    private func message(_ title: String, symbol: String) -> some View {
        VStack(spacing: 12) {
            Image(systemName: symbol).font(.system(size: 28)).foregroundStyle(CoffeePeekNativeStyle.secondary)
            Text(title).multilineTextAlignment(.center)
        }.padding(.vertical, 24).frame(maxWidth: .infinity)
    }
    private func text(_ key: String) -> String { state.labels[key] ?? "" }
}

private func editorialPreviewState(detail: Bool = false) -> IosEditorialCollectionsState {
    let item = IosEditorialCollection(slug: "filter", title: "For filter lovers", descriptionText: "Coffee shops where filter coffee is worth a try.",
        coverUrl: nil, count: "Coffee shops: 6", geography: "Minsk", accessibility: "For filter lovers. Coffee shops: 6. Minsk")
    return IosEditorialCollectionsState(detailMode: detail, active: true, citySlug: "minsk",
        collections: [item, IosEditorialCollection(slug: "breakfast", title: "For breakfast", descriptionText: nil,
            coverUrl: nil, count: "Coffee shops: 8", geography: "All cities", accessibility: "For breakfast. Coffee shops: 8. All cities")],
        detail: detail ? item : nil, places: detail ? [IosEditorialPlace(shop: discoveryPreviewState().shops[0], cityName: "Minsk", note: "Pour-over and fresh pastries", openKnown: false)] : [],
        cities: [IosEditorialCity(slug: "minsk", title: "Minsk")], loading: false, refreshing: false, loadingMore: false,
        canLoadMore: false, failed: false, loadMoreFailed: false, unavailable: false, favoriteFailure: false,
        labels: discoveryPreviewState().labels.merging(["editorial-title": "CoffeePeek collections", "all": "All", "from": "From CoffeePeek",
            "global": "All cities", "back": "Back", "share": "Share", "city": "City"]) { _, next in next })
}

#Preview("Editorial feed light") { EditorialCollectionsFeed(state: editorialPreviewState(), actions: DiscoveryNativeActions()).padding().preferredColorScheme(.light) }
#Preview("Editorial feed dark") { EditorialCollectionsFeed(state: editorialPreviewState(), actions: DiscoveryNativeActions()).padding().background(CoffeePeekNativeStyle.background).preferredColorScheme(.dark) }
#Preview("Editorial catalog light") { EditorialCollectionsNativeScreen(state: editorialPreviewState(), actions: DiscoveryNativeActions()).preferredColorScheme(.light) }
#Preview("Editorial catalog dark") { EditorialCollectionsNativeScreen(state: editorialPreviewState(), actions: DiscoveryNativeActions()).preferredColorScheme(.dark) }
#Preview("Editorial catalog narrow large light") {
    EditorialCollectionsNativeScreen(state: editorialPreviewState(), actions: DiscoveryNativeActions(), bottomClearance: 84)
        .frame(width: 320).environment(\.dynamicTypeSize, .accessibility2).preferredColorScheme(.light)
}
#Preview("Editorial catalog narrow large dark") {
    EditorialCollectionsNativeScreen(state: editorialPreviewState(), actions: DiscoveryNativeActions(), bottomClearance: 84)
        .frame(width: 320).environment(\.dynamicTypeSize, .accessibility2).preferredColorScheme(.dark)
}
#Preview("Editorial detail light") { EditorialCollectionsNativeScreen(state: editorialPreviewState(detail: true), actions: DiscoveryNativeActions()).preferredColorScheme(.light) }
#Preview("Editorial detail dark") { EditorialCollectionsNativeScreen(state: editorialPreviewState(detail: true), actions: DiscoveryNativeActions()).preferredColorScheme(.dark) }

private struct EditorialCatalogExposure: ViewModifier {
    let actions: DiscoveryNativeActions
    let enabled: Bool
    let viewport: CGRect
    @State private var rect: CGRect = .zero
    func body(content: Content) -> some View {
        content.onGeometryChange(for: CGRect.self) { $0.frame(in: .global) } action: { next in
            rect = next
            publish(next)
        }.onChange(of: viewport) { _, _ in publish(rect) }
            .onAppear { publish(rect) }
            .onDisappear { if enabled { actions.visible("editorial-catalog", false) } }
    }
    private func publish(_ rect: CGRect) {
        guard enabled else { return }
        let intersection = rect.intersection(viewport)
        let area = rect.width * rect.height
        let shown = area > 0 && !intersection.isNull && intersection.width * intersection.height / area >= 0.1
        actions.visible("editorial-catalog", shown)
    }
}

#Preview("Editorial hero narrow large light") {
    EditorialCollectionsNativeScreen(state: editorialPreviewState(detail: true), actions: DiscoveryNativeActions(), topInset: 44)
        .frame(width: 320).environment(\.dynamicTypeSize, .accessibility2).preferredColorScheme(.light)
}
#Preview("Editorial hero narrow large dark") {
    EditorialCollectionsNativeScreen(state: editorialPreviewState(detail: true), actions: DiscoveryNativeActions(), topInset: 44)
        .frame(width: 320).environment(\.dynamicTypeSize, .accessibility2).preferredColorScheme(.dark)
}

private struct EditorialCityPickerSheet: View {
    let state: IosEditorialCollectionsState
    let select: (String) -> Void
    let close: () -> Void
    var body: some View {
        VStack(spacing: 0) {
            CoffeePeekNativeNavigationHeader(title: state.labels["city"] ?? "", backLabel: state.labels["dismiss"] ?? "", back: close)
            ScrollView {
                LazyVStack(spacing: 0) {
                    choice(state.labels["global"] ?? "", slug: "", selected: state.citySlug == nil)
                    ForEach(state.cities, id: \.slug) { city in
                        Divider().overlay(CoffeePeekNativeStyle.border)
                        choice(city.title, slug: city.slug, selected: state.citySlug == city.slug)
                    }
                }.padding(.horizontal, 16).background(CoffeePeekNativeStyle.surface, in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusCard)).padding(16)
            }
        }.font(CoffeePeekNativeStyle.font(.body)).background(CoffeePeekNativeStyle.background)
            .accessibilityAction(.escape, close)
    }
    private func choice(_ title: String, slug: String, selected: Bool) -> some View {
        CoffeePeekNativeChoiceRow(title: title, selected: selected, action: { select(slug) }) {
            CoffeePeekCityLandmark(slug: slug)
        }
    }
}

#Preview("Editorial city picker light") {
    EditorialCityPickerSheet(state: editorialPreviewState(), select: { _ in }, close: {}).preferredColorScheme(.light)
}
#Preview("Editorial city picker dark") {
    EditorialCityPickerSheet(state: editorialPreviewState(), select: { _ in }, close: {}).preferredColorScheme(.dark)
}
