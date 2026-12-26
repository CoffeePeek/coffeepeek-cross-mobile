import ComposeApp
import CoreImage
import SwiftUI
import UIKit

@MainActor
func makeOwnProfileController(profile: IosOwnProfile) -> UIViewController {
    OwnProfileHostingController(profile: profile)
}

private final class OwnProfileHostingController: UIHostingController<OwnProfileHost> {
    private let profile: IosOwnProfile
    private let model: OwnProfileModel

    init(profile: IosOwnProfile) {
        self.profile = profile
        let model = OwnProfileModel(profile: profile)
        self.model = model
        super.init(rootView: OwnProfileHost(model: model))
    }

    @MainActor required dynamic init?(coder: NSCoder) { return nil }

    override func viewSafeAreaInsetsDidChange() {
        super.viewSafeAreaInsetsDidChange()
        model.headerTopInset = view.safeAreaInsets.top
    }

    // SwiftUI may rebuild its state graph while UIKit retains the root tab.
    // The account lease ends only when that root controller is released.
    isolated deinit { profile.close() }
}

private struct OwnProfileHost: View {
    @ObservedObject var model: OwnProfileModel

    var body: some View {
        OwnProfileScreen(model: model)
            .allowsHitTesting(model.photoViewer == nil)
            .accessibilityHidden(model.photoViewer != nil)
            .coffeePeekPhotoViewer(model.photoViewer, languageTag: model.strings.languageTag,
                                   onDismiss: model.dismissPhotoViewer)
            .onAppear(perform: model.observe)
            .onDisappear(perform: model.stopObserving)
    }
}

private struct OwnProfileScreen: View {
    @ObservedObject var model: OwnProfileModel
    @State private var loyaltyPresented = false

    var body: some View {
        GeometryReader { geometry in
            ScrollViewReader { proxy in
                ScrollView {
                    VStack(alignment: .leading, spacing: 12) {
                        menu.padding(.horizontal, 16).padding(.top, model.headerTopInset).id("own-profile-top")
                        profileContent(viewport: geometry.size.height, width: geometry.size.width)
                    }
                    .padding(.bottom, 16)
                    .ownProfileCalendarAnimation(model.activity)
                }
                .accessibilityIdentifier("own-profile")
                .onChange(of: model.scrollRevision) { _, _ in proxy.scrollTo("own-profile-top", anchor: .top) }
            }
        }
        .safeAreaInset(edge: .bottom, alignment: .trailing, spacing: 0) { sectionControl }
        .ignoresSafeArea(.container, edges: [.top, .leading, .trailing])
        .font(CoffeePeekNativeStyle.font(.callout))
        .foregroundStyle(CoffeePeekNativeStyle.foreground)
        .tint(CoffeePeekNativeStyle.accent)
        .background(CoffeePeekNativeStyle.background.ignoresSafeArea())
        .confirmationDialog(model.strings["profile_logout_title"], isPresented: $model.logoutPresented,
                            titleVisibility: .visible) {
            Button(model.strings["profile_menu_logout"], role: .destructive, action: model.profile.logout)
            Button(model.strings["profile_cancel"], role: .cancel) {}
        } message: {
            Text(model.strings["profile_logout_message"])
        }
        .sheet(isPresented: $loyaltyPresented) {
            if let wallet = model.profile.loyaltyWallet() {
                OwnProfileLoyaltyWallet(wallet: wallet, strings: model.strings)
            }
        }
        .onChange(of: model.state.active) { _, active in
            if !active { loyaltyPresented = false }
        }
        .sheet(isPresented: model.connectionsPresented) {
            OwnProfileConnectionsSheet(model: model)
        }
    }

    @ViewBuilder
    private var sectionControl: some View {
        if model.state.active && model.state.identity != nil {
            switch model.selected {
            case .shelf:
                if let presenter = model.shelf as? CoffeePeekNativeShelfSettingsPresenting {
                    OwnProfileFloatingSectionControl(symbol: "gearshape",
                        label: ShelfNativeStrings(model.strings.languageTag)["shelf_settings"],
                        action: presenter.showShelfSettings)
                }
            case .collections:
                OwnProfileFloatingSectionControl(symbol: "chevron.right",
                    label: model.strings["profile_section_all_collections"],
                    action: model.profile.openCollections)
            case .checkIns:
                EmptyView()
            }
        }
    }

    private var menu: some View {
        CoffeePeekNativeRootHeader(title: model.strings["profile_title"]) {
            if model.state.active {
                Menu {
                    ownProfileEditButton(title: model.strings["profile_edit"], action: model.profile.edit)
                    if model.state.identity != nil {
                        Button(model.strings["loyalty_wallet"], systemImage: "wallet.bifold") {
                            loyaltyPresented = true
                        }
                    }
                    ForEach(OwnProfileContribution.allCases) { contribution in
                        Button(model.strings[contribution.resource], systemImage: contribution.symbol) {
                            model.profile.openContribution(kind: contribution.rawValue)
                        }
                    }
                    Button(model.strings["profile_menu_blocked_authors"], systemImage: "eye.slash",
                           action: model.profile.openBlocked)
                    Button(model.strings["profile_menu_logout"], systemImage: "rectangle.portrait.and.arrow.right",
                           role: .destructive) { model.logoutPresented = true }
                } label: {
                    Image(systemName: "ellipsis").frame(width: 48, height: 48)
                        .background(CoffeePeekNativeStyle.surface, in: Circle())
                        .overlay {
                            Circle().strokeBorder(CoffeePeekNativeStyle.border.opacity(0.45))
                                .allowsHitTesting(false)
                        }
                }
                .accessibilityLabel(model.strings["profile_actions"])
            }
        }
        .tint(CoffeePeekNativeStyle.foreground)
    }

    @ViewBuilder
    private func profileContent(viewport: CGFloat, width: CGFloat) -> some View {
        if let identity = model.state.identity {
            OwnProfileHeader(identity: identity, strings: model.strings, profile: model.profile,
                             select: model.selectStat)
                .padding(.horizontal, 16)
            if let activity = model.activity {
                OwnProfileActivityView(state: activity, model: model, strings: model.strings, availableWidth: width - 32)
                    .padding(.horizontal, 16)
            }
            OwnProfileTabs(selection: model.selected, strings: model.strings, select: model.selectByUser, equalWidth: true)
                .background(alignment: .bottom) {
                    Rectangle().fill(CoffeePeekNativeStyle.border.opacity(0.45)).frame(height: 1)
                }
                .padding(.horizontal, 16)
            profileTab(viewport: viewport)
        } else if model.state.loading || model.state.refreshing {
            CoffeePeekNativeLoader(size: 24).frame(maxWidth: .infinity, minHeight: 130)
                .accessibilityLabel(model.strings["profile_loading"])
        }
    }

    private var checkInsTab: some View {
        OwnProfileCheckIns(model: model)
    }

    @ViewBuilder
    private func profileTab(viewport: CGFloat) -> some View {
        switch model.selected {
        case .checkIns:
            checkInsTab
        case .collections:
            if let collections = model.collections {
                OwnProfileEmbedded(controller: collections, fitsContent: true)
                    .tint(CoffeePeekNativeStyle.foreground)
            }
        case .shelf:
            if let shelf = model.shelf {
                OwnProfileEmbedded(controller: shelf)
                    .frame(height: max(400, viewport))
            }
        }
    }
}

private struct OwnProfileFloatingSectionControl: View {
    let symbol: String
    let label: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: symbol).font(.system(size: 20, weight: .medium)).frame(width: 48, height: 48)
        }
        .buttonStyle(.plain).shopDetailGlassCircle()
        .foregroundStyle(CoffeePeekNativeStyle.foreground)
        .accessibilityLabel(label)
        .padding(.horizontal, 16).padding(.vertical, 12)
    }
}

@MainActor
private func ownProfileFloatingControlsPreview(barHeight: CGFloat) -> some View {
    let strings = OwnProfileStrings(languageTag: "ru")
    return ScrollView {
        ownProfileCollectionsPreview(strings: strings).padding(16)
    }
    .safeAreaInset(edge: .bottom, alignment: .trailing, spacing: 0) {
        OwnProfileFloatingSectionControl(symbol: "chevron.right",
            label: strings["profile_section_all_collections"], action: {})
    }
    .safeAreaInset(edge: .bottom, spacing: 0) {
        Label(strings["profile_title"], systemImage: "person.crop.circle")
            .frame(maxWidth: .infinity).frame(height: barHeight)
            .background(CoffeePeekNativeStyle.surfaceVariant)
    }
    .background(CoffeePeekNativeStyle.background).foregroundStyle(CoffeePeekNativeStyle.foreground)
}

@MainActor
private func ownProfileCollectionsPreview(strings: OwnProfileStrings) -> some View {
    VStack(spacing: 12) {
        OwnProfileTabs(selection: .collections, strings: strings, select: { _ in }, equalWidth: true)
        LazyVStack(spacing: 16) {
            ForEach(0..<4) { _ in
                RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusBlock).fill(CoffeePeekNativeStyle.surfaceVariant).aspectRatio(coffeePeekCollectionPhotoRatio, contentMode: .fit)
            }
        }
    }
}

#Preview("Floating profile controls light") {
    ownProfileFloatingControlsPreview(barHeight: 83).preferredColorScheme(.light)
}
#Preview("Floating profile controls dark") {
    ownProfileFloatingControlsPreview(barHeight: 110).preferredColorScheme(.dark).environment(\.dynamicTypeSize, .accessibility2)
}

@MainActor
final class OwnProfileModel: ObservableObject {
    @Published private(set) var state: IosOwnProfileState
    @Published private(set) var activity: IosOwnProfileActivity?
    @Published private(set) var selected: OwnProfileTab = .checkIns
    @Published private(set) var strings: OwnProfileStrings
    @Published private(set) var photoViewer: IosPhotoViewer?
    @Published var logoutPresented = false
    @Published private(set) var scrollRevision = 0
    @Published var headerTopInset: CGFloat = 0
    let profile: IosOwnProfile
    private(set) var shelf: UIViewController?
    private(set) var collections: UIViewController?
    private var observation: IosOwnProfileObservation?
    private var calendarObservation: IosOwnProfileObservation?
    private var expanded = false

    init(profile: IosOwnProfile) {
        self.profile = profile
        state = profile.current()
        strings = OwnProfileStrings(languageTag: profile.languageTag())
    }

    isolated deinit {
        observation?.cancel()
        calendarObservation?.cancel()
    }

    var connectionsPresented: Binding<Bool> {
        Binding(get: { self.state.connections.open }, set: { if !$0 { self.profile.closeConnections() } })
    }

    func observe() {
        guard observation == nil else { return }
        update(profile.current())
        profile.resume()
        if profile.shelfRequested() { openRequestedShelf() }
        if profile.checkInsRequested() { openRequestedCheckIns() }
        if profile.collectionsRequested() { openRequestedCollections() }
        observation = profile.observe(onState: { [weak self] in self?.update($0) },
                                      onLanguage: { [weak self] in self?.strings = OwnProfileStrings(languageTag: $0) },
                                      onShelf: { [weak self] in self?.openRequestedShelf() },
                                      onCheckIns: { [weak self] in self?.openRequestedCheckIns() },
                                      onCollections: { [weak self] in self?.openRequestedCollections() })
    }

    func stopObserving() {
        guard photoViewer == nil else { return }
        observation?.cancel()
        calendarObservation?.cancel()
        observation = nil
        calendarObservation = nil
    }

    func select(_ tab: OwnProfileTab) {
        if tab == .shelf && shelf == nil { shelf = profile.makeShelf() }
        if tab == .collections && collections == nil { collections = profile.makeCollections() }
        selected = tab
    }

    func selectByUser(_ tab: OwnProfileTab) {
        if tab == .collections && selected != .collections { profile.collectionsTabOpened() }
        select(tab)
    }

    func selectStat(_ stat: OwnProfileStat) {
        switch stat {
        case .checkIns: select(.checkIns)
        case .shops: profile.openContribution(kind: OwnProfileContribution.shops.rawValue)
        case .roasters: profile.openContribution(kind: OwnProfileContribution.roasters.rawValue)
        case .followers: profile.openConnections(followers: true)
        case .following: profile.openConnections(followers: false)
        case .avatar: photoViewer = profile.avatarViewer()
        }
    }

    func openPhoto(id: String, index: Int) {
        photoViewer = profile.checkInViewer(id: id, index: Int32(index))
    }

    func dismissPhotoViewer() { photoViewer = nil }

    func selectDay(_ date: String) {
        selected = .checkIns
        profile.selectDay(date: date)
    }

    func clearSelectedDay() { profile.clearSelectedDay() }

    func toggleActivity() {
        expanded.toggle()
        calendarObservation?.cancel()
        calendarObservation = nil
        observeCalendar()
    }

    private func update(_ next: IosOwnProfileState) {
        state = next
        if !next.active {
            calendarObservation?.cancel()
            calendarObservation = nil
            activity = nil
            photoViewer = nil
            logoutPresented = false
            shelf = nil
            collections = nil
            selected = .checkIns
        } else if next.identity != nil && calendarObservation == nil {
            observeCalendar()
        }
    }

    private func observeCalendar() {
        activity = profile.activity(expanded: expanded)
        calendarObservation = profile.observeActivity(expanded: expanded) { [weak self] in self?.activity = $0 }
    }

    private func openRequestedCheckIns() {
        selected = .checkIns
        profile.clearSelectedDay()
        profile.consumeCheckInsRequest()
        scrollRevision += 1
    }

    private func openRequestedShelf() {
        select(.shelf)
        profile.consumeShelfRequest()
    }

    private func openRequestedCollections() {
        select(.collections)
        profile.consumeCollectionsRequest()
    }
}

struct OwnProfileStrings {
    let languageTag: String
    private let bundle: Bundle
    private let table: String

    init(languageTag: String, table: String = "NativeOwnProfile") {
        self.languageTag = languageTag
        self.table = table
        let url = Bundle.main.url(forResource: languageTag, withExtension: "lproj")
        bundle = url.flatMap { Bundle(url: $0) } ?? .main
    }

    subscript(_ key: String) -> String {
        let label = bundle.localizedString(forKey: key, value: nil, table: table)
        if label != key || table == "NativeOwnProfile" { return label }
        return bundle.localizedString(forKey: key, value: nil, table: "NativeOwnProfile")
    }

    func count(_ key: String, _ value: Int) -> String {
        String(format: self[key], value)
    }

    func streak(_ days: Int) -> String {
        count("profile_streak_\(pluralForm(days))", days)
    }

    private func pluralForm(_ value: Int) -> String {
        let tail = value % 100
        let slavic = languageTag.hasPrefix("ru") || languageTag.hasPrefix("be")
        return !slavic ? (value == 1 ? "one" : "many")
            : (11...14).contains(tail) ? "many" : value % 10 == 1 ? "one" : (2...4).contains(value % 10) ? "few" : "many"
    }

    func connectionCount(_ value: Int?, followers: Bool) -> String {
        guard let value else { return self[followers ? "profile_followers" : "profile_following_title"] }
        let tail = value % 100
        let slavic = languageTag.hasPrefix("ru") || languageTag.hasPrefix("be")
        let form = !slavic ? (value == 1 ? "one" : "many")
            : (11...14).contains(tail) ? "many" : value % 10 == 1 ? "one" : (2...4).contains(value % 10) ? "few" : "many"
        return count("profile_connections_\(followers ? "followers" : "following")_\(form)", value)
    }
}

enum OwnProfileTab: String, CaseIterable, Identifiable {
    case checkIns = "profile_section_check_ins"
    case collections = "profile_section_favorites"
    case shelf = "profile_section_shelf"
    var id: Self { self }
}

private enum OwnProfileContribution: String, CaseIterable, Identifiable {
    case changes, shops, roasters
    var id: Self { self }
    var resource: String {
        switch self {
        case .changes: "profile_menu_shop_changes"
        case .shops: "profile_menu_submitted_shops"
        case .roasters: "profile_menu_submitted_roasters"
        }
    }
    var symbol: String {
        switch self {
        case .changes: "square.and.pencil"
        case .shops: "plus"
        case .roasters: "cup.and.saucer"
        }
    }
}

@MainActor
private func ownProfileEditButton(title: String, action: @escaping () -> Void) -> some View {
    Button(title, systemImage: "person.crop.circle", action: action)
}

@MainActor
private func ownProfileActionIconsPreview() -> some View {
    let strings = OwnProfileStrings(languageTag: "ru")
    return VStack(alignment: .leading, spacing: 16) {
        ownProfileEditButton(title: strings["profile_edit"], action: {})
        ForEach(OwnProfileContribution.allCases) { contribution in
            Label(strings[contribution.resource], systemImage: contribution.symbol)
        }
    }
    .labelStyle(.titleAndIcon).buttonStyle(.plain)
    .foregroundStyle(CoffeePeekNativeStyle.foreground)
    .padding(16).background(CoffeePeekNativeStyle.background)
}

#Preview("Profile action icons light") { ownProfileActionIconsPreview().preferredColorScheme(.light) }
#Preview("Profile action icons dark") { ownProfileActionIconsPreview().preferredColorScheme(.dark) }

struct OwnProfileSlot: Identifiable {
    let controller: UIViewController
    var id: ObjectIdentifier { ObjectIdentifier(controller) }
}

private struct OwnProfileLoyaltyWallet: View {
    let wallet: IosLoyaltyWallet
    let strings: OwnProfileStrings
    @Environment(\.dismiss) private var dismiss
    @Environment(\.scenePhase) private var scenePhase
    @State private var cards: [IosLoyaltyCard] = []
    @State private var rewards: [IosLoyaltyReward] = []
    @State private var cursor: String?
    @State private var loaded = false
    @State private var failed = false
    @State private var busy = false
    @State private var qrRequest: QRRequest?
    @State private var code: UIImage?

    var body: some View {
        NavigationStack {
            List {
                ForEach(cards, id: \.membershipId) { card in
                    Section(card.name) {
                        Text("\(card.progress) / \(card.threshold)")
                        ForEach(rewards.filter { $0.membershipId == card.membershipId }, id: \.id) { reward in
                            Button(strings["loyalty_redeem"], systemImage: "gift") {
                                qrRequest = QRRequest(membership: card.membershipId, reward: reward.id)
                            }
                        }
                    }
                }
                if let cursor, !busy {
                    Button(strings["loyalty_more"]) { Task { await load(cursor) } }
                }
                if busy { ProgressView() }
                if failed {
                    Button(strings["loyalty_retry"]) { Task { await load(nil) } }
                } else if loaded && cards.isEmpty {
                    Text(strings["loyalty_empty"])
                }
            }
            .navigationTitle(strings["loyalty_wallet"])
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .cancellationAction) {
                Button(strings["profile_cancel"], systemImage: "xmark", action: { dismiss() }).labelStyle(.iconOnly)
            } }
            .refreshable { await load(nil) }
            .task { await load(nil) }
            .sheet(item: $qrRequest, onDismiss: { code = nil; Task { await load(nil) } }) { request in
                VStack(spacing: 20) {
                    if let code {
                        Image(uiImage: code).interpolation(.none).resizable().scaledToFit()
                            .frame(maxWidth: 250).padding(20).background(.white, in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusBlock))
                            .accessibilityLabel(strings["loyalty_qr"])
                    } else { ProgressView() }
                    Button(strings["profile_cancel"]) { qrRequest = nil }
                }
                .presentationDetents([.medium])
                .task { await issue(request) }
            }
            .onChange(of: scenePhase) { _, phase in
                if phase != .active { code = nil; qrRequest = nil }
            }
        }
    }

    private func load(_ next: String?) async {
        guard !busy else { return }
        busy = true
        defer { busy = false }
        do {
            guard let page = try await wallet.load(cursor: next), !Task.isCancelled else { failed = true; return }
            cards = next == nil ? page.cards : cards + page.cards.filter { candidate in
                !cards.contains { $0.membershipId == candidate.membershipId }
            }
            rewards = next == nil ? page.rewards : rewards + page.rewards.filter { candidate in
                !rewards.contains { $0.id == candidate.id }
            }
            cursor = page.nextCursor
            loaded = true
            failed = false
        } catch { failed = !Task.isCancelled }
    }

    private func issue(_ request: QRRequest) async {
        let start = ContinuousClock.now
        guard let qr = try? await wallet.issue(requestId: request.id.uuidString,
                                               membershipId: request.membership, rewardId: request.reward),
              !Task.isCancelled, qrRequest?.id == request.id,
              let filter = CIFilter(name: "CIQRCodeGenerator") else {
            if qrRequest?.id == request.id { qrRequest = nil; failed = true }
            return
        }
        let deadline = start + .milliseconds(qr.lifetimeMillis)
        guard ContinuousClock.now < deadline else { qrRequest = nil; return }
        filter.setValue(Data(qr.token.utf8), forKey: "inputMessage")
        if let output = filter.outputImage, let image = CIContext().createCGImage(output, from: output.extent) {
            code = UIImage(cgImage: image)
        } else { qrRequest = nil; failed = true; return }
        while wallet.isActive(), ContinuousClock.now < deadline, !Task.isCancelled {
            try? await Task.sleep(for: .milliseconds(250))
        }
        if qrRequest?.id == request.id { code = nil; qrRequest = nil }
    }

    private struct QRRequest: Identifiable {
        let id = UUID()
        let membership: String
        let reward: String?
    }
}
