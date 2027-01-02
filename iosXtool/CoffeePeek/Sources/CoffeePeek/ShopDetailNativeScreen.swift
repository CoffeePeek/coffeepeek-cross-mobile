import ComposeApp
import SwiftUI

struct ShopDetailNativeScreen: View {
    let state: ShopDetailNativeData
    let actions: ShopDetailNativeActions
    let topInset: CGFloat
    let bottomInset: CGFloat
    let owner: () -> AnyView
    let card: (ShopCheckInListRow) -> AnyView
    @State private var selectedPhoto = 0
    @State private var viewportWidth: CGFloat = 320
    @State private var visibleNames: Set<String> = []
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private func text(_ key: String) -> String { state.labels[key] ?? "" }

    var body: some View {
        GeometryReader { geometry in
            ZStack(alignment: .topLeading) {
                if let details = state.details { content(details) } else { status }
                if state.details == nil { back.padding(.top, topInset + 12).padding(.leading, 12) }
                if let message = state.message {
                    VStack { Spacer(); ShopDetailToastView(message: message, dismissLabel: text("dismiss"), dismiss: actions.dismissMessage) }
                        .padding(.bottom, bottomInset + 80)
                }
            }
            .coordinateSpace(name: "shop-detail")
            .onAppear { viewportWidth = geometry.size.width }
            .onChange(of: geometry.size.width) { _, width in viewportWidth = width }
            .onPreferenceChange(ShopDetailExposureFrames.self) { frames in
                let viewport = CGRect(origin: .zero, size: geometry.size)
                let names = Set(frames.values.filter { item in
                    let area = item.rect.width * item.rect.height
                    let visible = item.rect.intersection(viewport)
                    return area > 0 && !visible.isNull && visible.width * visible.height / area >= 0.1
                }.map(\.feature))
                visibleNames = names
                actions.visible(names)
            }
        }
        .font(CoffeePeekNativeStyle.font(.callout)).foregroundStyle(CoffeePeekNativeStyle.foreground)
        .background(CoffeePeekNativeStyle.background).tint(CoffeePeekNativeStyle.accent)
        .allowsHitTesting(state.active)
        .sheet(isPresented: Binding(get: { state.priceVisible }, set: { if !$0 { actions.call("dismiss-price") } })) {
            priceInformation
                .presentationDetents([.medium, .large])
                .presentationDragIndicator(.visible)
                .presentationBackground(CoffeePeekNativeStyle.surface)
        }
        .sheet(isPresented: Binding(get: { state.waveVisible }, set: { if !$0 { actions.call("dismiss-wave") } })) {
            waveInformation
                .presentationDetents([.medium, .large])
                .presentationDragIndicator(.visible)
                .presentationBackground(CoffeePeekNativeStyle.surface)
        }
        .onAppear { actions.visible(visibleNames) }
        .onDisappear { actions.visible([]) }
    }

    private func content(_ details: IosShopDetails) -> some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 16) {
                hero(details)
                stats(details).padding(.horizontal, 16)
                if state.loading { CoffeePeekNativeLoader(label: text("refreshing")).frame(maxWidth: .infinity) }
                if state.failed { recovery }
                ShopDetailNativeInformation(details: details, scheduleExpanded: state.scheduleExpanded,
                    featuresExpanded: state.featuresExpanded, labels: state.labels, actions: actions)
                    .padding(.horizontal, 16)
                checkIns
                if !details.similar.isEmpty {
                    ShopDetailNativeSimilar(title: text("similar"), shops: details.similar, actions: actions)
                }
                Button { actions.call("report-shop") } label: {
                    VStack(alignment: .leading, spacing: 6) {
                        Text(text("report")).font(CoffeePeekNativeStyle.font(.headline))
                        Text(text("report-body")).foregroundStyle(CoffeePeekNativeStyle.secondary)
                    }.frame(maxWidth: .infinity, alignment: .leading).padding(16)
                }.buttonStyle(.plain)
                    .background(CoffeePeekNativeStyle.surface, in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusCard))
                    .overlay { RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusCard).strokeBorder(CoffeePeekNativeStyle.border).allowsHitTesting(false) }
                    .padding(.horizontal, 16)
            }
            .padding(.bottom, 16)
            .animation(reduceMotion ? nil : .easeInOut(duration: 0.25), value: state.scheduleExpanded)
        }
        .scrollIndicators(.hidden)
        .safeAreaInset(edge: .bottom, spacing: 0) { footer(details) }
    }

    private func hero(_ details: IosShopDetails) -> some View {
        ZStack(alignment: .bottomLeading) {
            heroPhotos(details)
            LinearGradient(colors: [.black.opacity(0.2), .clear, .black.opacity(0.8)], startPoint: .top, endPoint: .bottom)
                .allowsHitTesting(false)
            heroIdentity(details)
            VStack {
                toolbar
                Spacer()
            }
        }
        .frame(height: dynamicTypeSize.isAccessibilitySize ? 470 + topInset : 300 + topInset)
        .clipShape(UnevenRoundedRectangle(bottomLeadingRadius: 16, bottomTrailingRadius: 16))
        .shopDetailExposure("Photos", id: "hero", enabled: !details.photos.isEmpty)
        .onChange(of: details.photos.map(\.id)) { _, _ in selectedPhoto = min(selectedPhoto, max(0, details.photos.count - 1)) }
    }

    @ViewBuilder private func heroPhotos(_ details: IosShopDetails) -> some View {
        if details.photos.isEmpty { CoffeePeekPhotoPlaceholder() }
        else {
            TabView(selection: $selectedPhoto) {
                ForEach(Array(details.photos.enumerated()), id: \.element.id) { index, photo in
                    Button { actions.call("hero-photo", "", index) } label: {
                        CoffeePeekCardImage(url: photo.url, symbol: nil, loadImage: actions.image)
                    }.buttonStyle(.plain).accessibilityLabel(photo.label).tag(index)
                }
            }.tabViewStyle(.page(indexDisplayMode: .never))
        }
    }

    private func heroIdentity(_ details: IosShopDetails) -> some View {
        let layout = dynamicTypeSize.isAccessibilitySize
            ? AnyLayout(VStackLayout(alignment: .leading, spacing: 12))
            : AnyLayout(HStackLayout(alignment: .bottom, spacing: 12))
        return layout {
            heroNameAddress(details)
            ShopHeroPhotoMetadata(kind: details.kind, position: details.photos.count > 1
                ? "\(min(selectedPhoto, details.photos.count - 1) + 1) / \(details.photos.count)" : nil)
        }.foregroundStyle(.white).padding(16).padding(.top, topInset + 60)
    }

    private func heroNameAddress(_ details: IosShopDetails) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(details.title).font(CoffeePeekNativeStyle.font(.title3)).lineLimit(3)
                .accessibilityAddTraits(.isHeader)
            if let address = details.address, !address.isEmpty {
                Button { actions.call("map") } label: { Label(address, systemImage: "mappin.and.ellipse") }
                    .buttonStyle(.plain).disabled(!details.canRoute).accessibilityLabel(text("map"))
            } else if details.canRoute {
                Button(text("map")) { actions.call("map") }
            }
        }.frame(maxWidth: .infinity, alignment: .leading)
    }

    private var toolbar: some View {
        HStack(spacing: 8) {
            back
            Spacer(minLength: 0)
            wantToTry
            Button { actions.call("favorite") } label: {
                ZStack {
                    CoffeePeekLikeIcon(selected: state.favorite, isLoading: state.favoriteBusy)
                        .opacity(state.favoriteBusy ? 0 : 1)
                    if state.favoriteBusy {
                        CoffeePeekNativeLoader(label: text("loading"), size: 22).accessibilityHidden(true)
                    }
                }
                    .frame(width: 48, height: 48).contentShape(Circle())
            }.buttonStyle(.plain).shopDetailGlassCircle().disabled(!state.favoriteEnabled || state.favoriteBusy)
                .accessibilityLabel(state.favoriteLabel).shopDetailExposure("Favorite", id: "favorite")
            actionButton("square.and.arrow.up", label: text("share"), name: "share")
                .shopDetailExposure("Share", id: "share")
            owner().frame(width: 48, height: 48)
        }.padding(.horizontal, 12).padding(.top, topInset + 8)
    }

    /// One tap plans a visit or drops the plan; the heart beside it is for places already loved.
    private var wantToTry: some View {
        Button { actions.call("want-to-try") } label: {
            Image(systemName: state.wantToTry ? "bookmark.fill" : "bookmark").font(.system(size: 20))
                .foregroundStyle(state.wantToTry ? CoffeePeekNativeStyle.accent : CoffeePeekNativeStyle.foreground)
                .frame(width: 48, height: 48).contentShape(Circle())
        }
        .buttonStyle(.plain).shopDetailGlassCircle().disabled(state.wantToTryBusy)
        .accessibilityLabel(state.wantToTryLabel).accessibilityAddTraits(state.wantToTry ? .isSelected : [])
    }

    private var back: some View { actionButton("chevron.left", label: text("back"), name: "back") }

    private func actionButton(_ symbol: String, label: String, name: String) -> some View {
        Button { actions.call(name) } label: {
            Image(systemName: symbol).font(.system(size: 20)).foregroundStyle(CoffeePeekNativeStyle.foreground)
                .frame(width: 48, height: 48).contentShape(Circle())
        }.buttonStyle(.plain).shopDetailGlassCircle().accessibilityLabel(label)
    }

    private func stats(_ details: IosShopDetails) -> some View {
        let items = statItems(details)
        return Group {
            if items.count > 3 {
                VStack(spacing: 8) {
                    HStack(alignment: .top, spacing: 8) {
                        stat(items[0], compact: false)
                        stat(items[1], compact: false)
                    }
                    HStack(alignment: .top, spacing: 8) {
                        stat(items[2], compact: false)
                        stat(items[3], compact: false)
                    }
                }
            } else {
                ViewThatFits(in: .horizontal) {
                    HStack(alignment: .top, spacing: 8) {
                        ForEach(items) { item in stat(item, compact: true) }
                    }
                    VStack(spacing: 8) {
                        ForEach(items) { item in stat(item, compact: false) }
                    }
                }
            }
        }
    }

    private struct StatItem: Identifiable {
        let id: String
        let value: String
        let subtitle: String
        let symbol: String
        let action: String?
    }

    private func statItems(_ details: IosShopDetails) -> [StatItem] {
        var items = [StatItem(id: "rating", value: details.rating, subtitle: details.reviews, symbol: "star.fill", action: "check-ins")]
        if let distance = details.distance {
            items.append(StatItem(id: "distance", value: distance, subtitle: text("distance"), symbol: "location", action: nil))
        }
        if let price = details.priceValue {
            items.append(StatItem(id: "price", value: price, subtitle: text("price"), symbol: "average-check", action: "price"))
        }
        if let wave = details.waveValue {
            items.append(StatItem(id: "wave", value: wave, subtitle: text("wave"), symbol: "water.waves", action: "wave"))
        }
        return items
    }

    @ViewBuilder private func stat(_ item: StatItem, compact: Bool) -> some View {
        let content = statContent(item.value, subtitle: item.subtitle, symbol: item.symbol, compact: compact)
        if let action = item.action {
            Button { actions.call(action) } label: { content }.buttonStyle(.plain)
        } else {
            content
        }
    }

    private func statContent(_ value: String, subtitle: String, symbol: String, compact: Bool) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack(spacing: 5) {
                Group {
                    if symbol == "average-check" {
                        CoffeePeekAverageCheckGlyph()
                            .stroke(style: StrokeStyle(lineWidth: 0.9, lineCap: .round, lineJoin: .round))
                            .frame(width: 13, height: 13)
                    } else {
                        Image(systemName: symbol).font(.system(size: 13))
                    }
                }
                    .foregroundStyle(symbol == "star.fill" ? CoffeePeekNativeStyle.accent : CoffeePeekNativeStyle.secondary)
                    .accessibilityHidden(true)
                Text(value).font(CoffeePeekNativeStyle.font(.callout, weight: "SemiBold"))
                    .fixedSize(horizontal: compact, vertical: false)
            }.foregroundStyle(CoffeePeekNativeStyle.foreground)
            Text(subtitle).font(CoffeePeekNativeStyle.font(.small))
                .foregroundStyle(CoffeePeekNativeStyle.secondary)
                .fixedSize(horizontal: compact, vertical: false)
        }
        .frame(maxWidth: .infinity, minHeight: 46, alignment: .leading)
        .padding(8)
        .background(CoffeePeekNativeStyle.surface, in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusPhoto))
        .overlay { RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusPhoto).strokeBorder(CoffeePeekNativeStyle.border).allowsHitTesting(false) }
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }

    private var status: some View {
        VStack(spacing: 16) {
            if state.loading { CoffeePeekNativeLoader(label: text("loading")) }
            else { Text(text("error")).font(CoffeePeekNativeStyle.font(.title3)); recovery }
        }.padding(24).frame(maxWidth: .infinity, maxHeight: .infinity)
    }

    private var recovery: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(text("error-body")).foregroundStyle(CoffeePeekNativeStyle.secondary)
            CoffeePeekNativeActionButton(title: text("retry")) { actions.call("retry") }
        }.padding(.horizontal, 16)
    }

    private var checkIns: some View {
        VStack(alignment: .leading, spacing: 16) {
            shopDetailCheckInsHeader(title: text("check-ins"), label: text("all-check-ins"),
                showAll: !state.rows.isEmpty, onOpen: { actions.call("check-ins") })
                .padding(.horizontal, 16)
            if !state.rows.isEmpty {
                ShopCheckInListRatings(overall: state.overall, count: state.checkInCount, isSample: state.sample,
                    breakdown: state.breakdown, strings: ShopCheckInListStrings(languageTag: state.languageTag))
                    .padding(.horizontal, 16)
                checkInCarousel
            }
            if state.rows.isEmpty { Text(text("checkins-empty")).padding(.horizontal, 16) }
            if !state.loggedIn && !state.rows.isEmpty {
                CoffeePeekGuestAccountCard(prompt: text("guest"), loginTitle: text("sign-in"),
                    noAccountPrompt: text("no-account"), registerTitle: text("register"),
                    login: { actions.call("sign-in") }, register: { actions.call("register") })
                    .padding(.horizontal, 16)
            }
        }
    }

    private var checkInWidth: CGFloat {
        let available = max(1, viewportWidth - 32)
        let multiple = state.rows.count + state.hiddenCheckIns > 1
        if !state.loggedIn && multiple { return min(320, max(1, available - 68)) }
        return multiple ? min(320, available) : available
    }

    private var checkInCarousel: some View {
        ScrollView(.horizontal) {
            HStack(alignment: .top, spacing: 12) {
                ForEach(state.rows) { row in card(row).frame(width: checkInWidth).fixedSize(horizontal: false, vertical: true) }
                ForEach(0..<state.hiddenCheckIns, id: \.self) { _ in
                    ShopCheckInGuestPlaceholder().frame(width: checkInWidth)
                }
            }.padding(.horizontal, 16)
        }.scrollIndicators(.hidden)
    }

    private func footer(_ details: IosShopDetails) -> some View {
        HStack(spacing: 12) {
            if details.canRoute {
                actionButton("arrow.triangle.turn.up.right.diamond", label: text("route"), name: "route")
                    .fixedSize().shopDetailExposure("Directions", id: "directions")
            }
            Button { actions.call("check-in") } label: {
                Label(text("check-in"), systemImage: "plus")
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 12)
                    .frame(maxWidth: .infinity, minHeight: 48)
                    .contentShape(Capsule())
            }
            .buttonStyle(.plain)
            .foregroundStyle(CoffeePeekNativeStyle.onAccent)
            .shopDetailGlassPrimary()
            .shopDetailExposure("CheckIn", id: "check-in")
        }
        .font(CoffeePeekNativeStyle.font(.headline))
        .frame(maxWidth: .infinity).padding(.horizontal, 16).padding(.vertical, 12).padding(.bottom, bottomInset)
    }

    private var priceInformation: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                HStack {
                    Text(text("price")).font(CoffeePeekNativeStyle.font(.title3))
                    Spacer()
                    Button { actions.call("dismiss-price") } label: { Image(systemName: "xmark").frame(width: 44, height: 44) }
                        .accessibilityLabel(text("price-dismiss"))
                }
                ForEach(state.details?.priceTiers ?? [], id: \.count) { tier in
                    HStack(spacing: 16) {
                        Text(Array(repeating: "Br", count: Int(tier.count)).joined(separator: " "))
                            .fontWeight(.semibold).frame(minWidth: 52, alignment: .leading)
                        Text(tier.label).frame(maxWidth: .infinity, alignment: .leading)
                        if tier.selected { Image(systemName: "checkmark").foregroundStyle(CoffeePeekNativeStyle.accent) }
                    }.padding(12).background(tier.selected ? CoffeePeekNativeStyle.accent.opacity(0.15) : .clear,
                        in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusBlock))
                        .accessibilityElement(children: .combine)
                        .accessibilityValue(tier.selected ? text("price-selected") : "")
                }
            }.padding(20).foregroundStyle(CoffeePeekNativeStyle.foreground)
        }
        .background(CoffeePeekNativeStyle.surface.ignoresSafeArea())
    }

    private var waveInformation: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                HStack {
                    Text(text("wave")).font(CoffeePeekNativeStyle.font(.title3))
                    Spacer()
                    Button { actions.call("dismiss-wave") } label: { Image(systemName: "xmark").frame(width: 44, height: 44) }
                        .accessibilityLabel(text("wave-dismiss"))
                }
                ForEach(state.details?.waveTiers ?? [], id: \.numeral) { tier in
                    HStack(spacing: 16) {
                        Text(tier.numeral).fontWeight(.semibold).frame(minWidth: 24)
                        Text(tier.label).frame(maxWidth: .infinity, alignment: .leading)
                        if tier.selected { Image(systemName: "checkmark").foregroundStyle(CoffeePeekNativeStyle.accent) }
                    }.padding(12).background(tier.selected ? CoffeePeekNativeStyle.accent.opacity(0.15) : .clear,
                        in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusBlock))
                        .accessibilityElement(children: .combine)
                        .accessibilityValue(tier.selected ? text("wave-selected") : "")
                }
            }.padding(20).foregroundStyle(CoffeePeekNativeStyle.foreground)
        }
        .background(CoffeePeekNativeStyle.surface.ignoresSafeArea())
    }
}

private struct ShopHeroPhotoMetadata: View {
    let kind: String
    let position: String?

    var body: some View {
        VStack(alignment: .trailing, spacing: 8) {
            Text(kind).font(CoffeePeekNativeStyle.font(.small, weight: "Bold"))
                .foregroundStyle(CoffeePeekNativeStyle.accent)
                .multilineTextAlignment(.trailing)
                .padding(.horizontal, 10).padding(.vertical, 6)
                .background(.black.opacity(0.3), in: Capsule())
                .overlay { Capsule().strokeBorder(CoffeePeekNativeStyle.accent, lineWidth: 1) }
            if let position {
                Text(position).font(CoffeePeekNativeStyle.font(.small)).foregroundStyle(.white)
            }
        }
    }
}

#Preview("Shop hero badge light") {
    ShopHeroPhotoMetadata(kind: "SPECIALTY", position: "1 / 4").padding().background(.gray).preferredColorScheme(.light)
}
#Preview("Shop hero badge dark") {
    ShopHeroPhotoMetadata(kind: "SPECIALTY", position: "1 / 4").padding().background(.black).preferredColorScheme(.dark)
}

@MainActor
private func shopDetailCheckInsHeader(title: String, label: String, showAll: Bool, onOpen: @escaping () -> Void) -> some View {
    HStack {
        Text(title).font(CoffeePeekNativeStyle.font(.title3))
            .accessibilityAddTraits(.isHeader)
        Spacer()
        if showAll {
            CoffeePeekNativeSeeAllButton(title: label, action: onOpen)
        }
    }.foregroundStyle(CoffeePeekNativeStyle.foreground)
}

@MainActor
private func shopDetailCheckInsHeaderPreview() -> some View {
    VStack(spacing: 16) {
        shopDetailCheckInsHeader(title: "Check-ins", label: "All check-ins", showAll: true, onOpen: {})
        shopDetailCheckInsHeader(title: "Check-ins", label: "All check-ins", showAll: false, onOpen: {})
    }.padding(16).background(CoffeePeekNativeStyle.background)
}

#Preview("Shop check-in header light") { shopDetailCheckInsHeaderPreview().preferredColorScheme(.light) }
#Preview("Shop check-in header dark") { shopDetailCheckInsHeaderPreview().preferredColorScheme(.dark) }
#Preview("Shop check-in header accessibility light") {
    shopDetailCheckInsHeaderPreview().dynamicTypeSize(.accessibility2).preferredColorScheme(.light)
}
#Preview("Shop check-in header accessibility dark") {
    shopDetailCheckInsHeaderPreview().dynamicTypeSize(.accessibility2).preferredColorScheme(.dark)
}

struct ShopDetailExposureFrame: Equatable { let feature: String; let rect: CGRect }
struct ShopDetailExposureFrames: PreferenceKey {
    static var defaultValue: [String: ShopDetailExposureFrame] { [:] }
    static func reduce(value: inout [String: ShopDetailExposureFrame], nextValue: () -> [String: ShopDetailExposureFrame]) {
        value.merge(nextValue(), uniquingKeysWith: { _, next in next })
    }
}
extension View {
    func shopDetailExposure(_ feature: String, id: String, enabled: Bool = true) -> some View {
        background {
            if enabled {
                GeometryReader { geometry in
                    Color.clear.preference(key: ShopDetailExposureFrames.self,
                        value: [id: ShopDetailExposureFrame(feature: feature, rect: geometry.frame(in: .named("shop-detail")))])
                }
            }
        }
    }
}


func shopDetailPreviewData() -> ShopDetailNativeData {
    var state = ShopDetailNativeData()
    state.details = IosShopDetails(id: "preview", slug: "preview", title: "CoffeePeek Specialty",
        summary: "Coffee, fresh pastries, and a calm atmosphere.", address: "12 Quiet Street", distance: "350 m",
        kind: "SPECIALTY", rating: "4.8", reviews: "24 check-ins", isOpen: true, canRoute: true, photos: [],
        roasters: [IosShopDetailRoaster(id: "preview-roaster", name: "Local Roastery", photo: nil, label: "Open roaster")],
        shelf: [IosShopDetailCoffee(slug: "ethiopia", name: "Ethiopia", roaster: "Local Roastery", weights: "250 · 500 g")],
        beans: ["Ethiopia", "Brazil"], equipment: ["V60", "AeroPress"], scheduleStatus: "Open until 22:00",
        schedule: ["Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"].enumerated().map {
            IosShopDetailSchedule(day: $0.element, hours: "09:00 – 22:00", today: $0.offset == 0)
        },
        menu: IosShopDetailMenu(groups: [[IosShopDetailMenuItem(id: "flat-white", title: "Flat white", amount: "5.50", currency: "BYN", priceLabel: "5.50 Belarusian rubles")]], photos: [], updatedLabel: "Updated 11/18/2026"),
        contacts: [IosShopDetailContact(kind: "website", title: "coffeepeek.app", target: "https://coffeepeek.app", copyable: false, label: "Open website")],
        features: [IosShopDetailFeature(name: "Wi-Fi", icon: nil),
            IosShopDetailFeature(name: "Bike parking", icon: nil)],
        featureToggle: "Show all",
        priceValue: "8 BYN",
        priceTiers: [IosShopDetailPriceTier(count: 2, label: "Around 8 BYN", selected: true)],
        waveValue: "II",
        waveTiers: [IosShopDetailWaveTier(numeral: "II", label: "Espresso and milk drinks", selected: true)],
        similar: [IosShopDetailSimilar(slug: "lab", title: "Taste Lab", address: "12 Quiet Street", photo: nil, rating: "4.8", reviewCount: 24),
            IosShopDetailSimilar(slug: "corner", title: "A corner coffee shop with a long name by the park",
                address: "3 Station Square, entrance from the yard", photo: nil, rating: nil, reviewCount: 0)])
    state.labels = shopDetailPreviewLabels
    return state
}

private var shopDetailPreviewLabels: [String: String] {
    ["back": "Back", "share": "Share", "description": "Description", "roasters": "Roasters", "branchShelf": "Beans in stock",
        "similar": "Similar coffee shops",
        "beans": "Coffee", "equipment": "Equipment", "hours": "Opening hours", "menu": "Menu", "contacts": "Contacts",
        "features": "Features", "route": "Directions", "check-in": "Check in", "check-ins": "Check-ins",
        "price": "Cappuccino", "wave": "Coffee wave",
        "all-check-ins": "All check-ins", "hours-expand": "Show opening hours", "hours-collapse": "Hide opening hours",
        "distance": "From you", "checkins-empty": "Be the first to check in", "report": "Spotted a mistake?",
        "report-body": "Help us make CoffeePeek better"]
}

@MainActor
private func shopDetailPreview() -> some View {
    ShopDetailNativeScreen(state: shopDetailPreviewData(), actions: ShopDetailNativeActions(), topInset: 44, bottomInset: 20,
        owner: { AnyView(Color.clear.frame(width: 48, height: 48)) }, card: { _ in AnyView(EmptyView()) })
}

#Preview("Shop detail light") { shopDetailPreview().preferredColorScheme(.light) }
#Preview("Shop detail dark") { shopDetailPreview().preferredColorScheme(.dark) }
