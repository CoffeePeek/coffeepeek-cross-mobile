import ComposeApp
import SwiftUI
import UIKit

enum OwnProfileStat: Equatable { case checkIns, shops, roasters, favorites, wantToTry, followers, following, avatar, streak, rank }

struct CoffeePeekProfileSheetHeader: View {
    let title: String
    let closeLabel: String
    let close: () -> Void

    var body: some View {
        HStack(spacing: 12) {
            Text(title).font(CoffeePeekNativeStyle.font(.title3))
                .frame(maxWidth: .infinity, alignment: .leading).accessibilityAddTraits(.isHeader)
            Button(action: close) { Image(systemName: "xmark").frame(width: 44, height: 44) }
                .buttonStyle(.plain).shopDetailGlassCircle().accessibilityLabel(closeLabel)
        }
    }
}

struct CoffeePeekProfilePersonRow: View {
    let person: IosOwnProfileFollower
    let hint: String
    let loadImage: ProfileImageLoader
    let open: () -> Void

    var body: some View {
        Button(action: open) {
            HStack(spacing: 12) {
                OwnProfileImage(url: person.avatar, symbol: "person.crop.circle", loadImage: loadImage)
                    .frame(width: 40, height: 40).clipShape(Circle())
                Text(person.name).frame(maxWidth: .infinity, alignment: .leading)
                Image(systemName: "chevron.right").foregroundStyle(CoffeePeekNativeStyle.secondary).accessibilityHidden(true)
            }.frame(minHeight: 48).contentShape(Rectangle())
        }.buttonStyle(.plain).disabled(person.slug.isEmpty).accessibilityHint(hint)
    }
}

@MainActor
private func profileConnectionsPreview() -> some View {
    VStack(spacing: 16) {
        CoffeePeekProfileSheetHeader(title: "Followers", closeLabel: "Close", close: {})
        CoffeePeekProfilePersonRow(person: IosOwnProfileFollower(slug: "preview", name: "CoffeePeek", avatar: nil),
            hint: "Open profile", loadImage: { _, _ in nil }, open: {})
    }.padding().background(CoffeePeekNativeStyle.background)
}
#Preview("Profile connections light") { profileConnectionsPreview().preferredColorScheme(.light) }
#Preview("Profile connections dark") { profileConnectionsPreview().preferredColorScheme(.dark) }

struct OwnProfileEmbedded: View {
    let controller: UIViewController
    var drawsBackground = true
    var fitsContent = false

    var body: some View {
        OwnProfileControllerRepresentable(controller: controller, fitsContent: fitsContent)
            .background(drawsBackground ? CoffeePeekNativeStyle.background : .clear)
    }
}

private struct OwnProfileControllerRepresentable: UIViewControllerRepresentable {
    let controller: UIViewController
    let fitsContent: Bool
    func makeUIViewController(context: Context) -> UIViewController { controller }
    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
    func sizeThatFits(_ proposal: ProposedViewSize, uiViewController: UIViewController, context: Context) -> CGSize? {
        guard fitsContent, let width = proposal.width, let content = controller as? CoffeePeekNativeContentSizing else { return nil }
        return content.contentSize(width: width)
    }
}

@MainActor
protocol CoffeePeekNativeContentSizing: AnyObject {
    func contentSize(width: CGFloat) -> CGSize
}

struct OwnProfileHeader: View {
    let identity: IosOwnProfileIdentity
    let strings: OwnProfileStrings
    let profile: IosOwnProfile?
    let select: (OwnProfileStat) -> Void
    var enabled: (OwnProfileStat) -> Bool = { _ in true }
    var imageLoader: ProfileImageLoader?
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @ScaledMetric(relativeTo: .caption) private var threeStatsWidth: CGFloat = 168

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            ViewThatFits(in: .horizontal) {
                inlineIdentity(avatarSize: 88)
                inlineIdentity(avatarSize: 56)
                VStack(alignment: .leading, spacing: 12) {
                    HStack(spacing: 12) {
                        avatar(size: 88)
                        name
                    }
                    counts
                }
            }
            CoffeePeekProfileAboutLine(identity: identity, strings: strings)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private func inlineIdentity(avatarSize: CGFloat) -> some View {
        HStack(alignment: .center, spacing: 12) {
            avatar(size: avatarSize)
            VStack(alignment: .leading, spacing: 6) {
                name
                counts
            }
            .frame(minWidth: threeStatsWidth)
        }
    }

    @ViewBuilder
    private var counts: some View {
        if dynamicTypeSize.isAccessibilitySize {
            countsGrid
        } else {
            HStack(alignment: .top, spacing: 8) { checkIns; followers; following }
        }
    }

    private var countsGrid: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack { checkIns; followers }
            following
        }
    }

    private var checkIns: some View { stat(.checkIns, count: identity.checkIns, key: "profile_stat_check_ins") }
    private var followers: some View { stat(.followers, count: identity.followers, key: "profile_stat_followers") }
    /// A dash until its own request answers.
    private var following: some View { stat(.following, count: identity.following?.int32Value, key: "profile_following_title") }

    private var name: some View {
        Text("@" + String(identity.name.drop(while: { $0 == "@" }))).font(CoffeePeekNativeStyle.font(.title3))
            .lineLimit(2)
            .accessibilityAddTraits(.isHeader)
    }

    @ViewBuilder
    private func avatar(size: CGFloat) -> some View {
        let image = avatarImage.frame(width: size, height: size).clipShape(Circle())
        if let avatar = identity.avatar, !avatar.isEmpty {
            Button { select(.avatar) } label: { image }
                .buttonStyle(.plain)
                .accessibilityLabel(strings["profile_open_avatar"])
        } else {
            image.accessibilityHidden(true)
        }
    }

    @ViewBuilder
    private var avatarImage: some View {
        if let url = identity.avatar, !url.isEmpty {
            OwnProfileImage(url: url, symbol: "person.crop.circle",
                            loadImage: imageLoader ?? profileImageLoader(profile))
        } else {
            LinearGradient(colors: [CoffeePeekNativeStyle.color(0xD4A84B), CoffeePeekNativeStyle.accent],
                           startPoint: .topLeading, endPoint: .bottomTrailing)
                .overlay {
                    Text(String(identity.name.drop(while: { $0 == "@" }).prefix(1)).uppercased())
                        .font(CoffeePeekNativeStyle.font(.title1))
                        .foregroundStyle(CoffeePeekNativeStyle.color(0x1A1412))
                }
        }
    }

    @ViewBuilder
    private func stat(_ kind: OwnProfileStat, count: Int32?, key: String) -> some View {
        let label = statLabel(count?.formatted() ?? "–", strings[key])
        if enabled(kind) && (kind == .checkIns || identity.canOpenFollowers) {
            Button { select(kind) } label: { label }
                .buttonStyle(.plain)
                .accessibilityElement(children: .combine)
        } else {
            label.accessibilityElement(children: .combine)
        }
    }

    private func statLabel(_ value: String, _ label: String) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            Text(value)
                .font(CoffeePeekNativeStyle.font(.headline, weight: "Bold"))
                .lineLimit(1)
            Text(label)
                .font(CoffeePeekNativeStyle.font(.small))
                .foregroundStyle(CoffeePeekNativeStyle.secondary)
                .lineLimit(dynamicTypeSize.isAccessibilitySize ? nil : 2)
                .fixedSize(horizontal: false, vertical: true)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .contentShape(Rectangle().inset(by: -4))
    }

}

/// Social networks, city and bio on one tight line. A bio that does not fit moves below as a whole and takes the full width;
/// a missing part leaves no gap or separator.
struct CoffeePeekProfileAboutLine: View {
    let identity: IosOwnProfileIdentity
    let strings: OwnProfileStrings

    private var city: String { identity.city ?? "" }
    private var about: String { identity.about ?? "" }
    private var hasHead: Bool { !identity.socials.isEmpty || !city.isEmpty }

    var body: some View {
        if hasHead || !about.isEmpty {
            Group {
                if !hasHead {
                    bio
                } else if about.isEmpty {
                    head
                } else {
                    ViewThatFits(in: .horizontal) {
                        HStack(spacing: 8) {
                            head
                            if !city.isEmpty { Text("•").accessibilityHidden(true) }
                            Text(about).lineLimit(1)
                        }
                        VStack(alignment: .leading, spacing: 6) { head; bio }
                    }
                }
            }
            .font(CoffeePeekNativeStyle.font(.callout))
            .foregroundStyle(CoffeePeekNativeStyle.secondary)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
    }

    private var bio: some View { Text(about).fixedSize(horizontal: false, vertical: true) }

    private var head: some View {
        HStack(spacing: 8) {
            ForEach(identity.socials, id: \.network, content: social)
            if !city.isEmpty {
                HStack(spacing: 4) {
                    icon(identity.cityIcon).accessibilityHidden(true)
                    Text(city).lineLimit(1)
                }
            }
        }
    }

    private func icon(_ image: UIImage) -> some View {
        Image(uiImage: image).renderingMode(.template).resizable().scaledToFit().frame(width: 22, height: 22)
    }

    /// As small as its icon to keep the line tight; the touch area reaches up and down past it.
    @ViewBuilder
    private func social(_ link: IosProfileSocial) -> some View {
        if let url = URL(string: link.url) {
            Link(destination: url) {
                icon(link.icon).foregroundStyle(CoffeePeekNativeStyle.secondary)
                    .padding(.horizontal, 4).padding(.vertical, 11).contentShape(Rectangle())
            }
            .padding(.horizontal, -4).padding(.vertical, -11)
            .accessibilityLabel(String(format: strings["profile_open_social"], link.network, link.username))
        }
    }
}

/// One scrolling row of numbers. A value that is not known yet has no card, so nothing here is a placeholder.
struct CoffeePeekProfileStatCards: View {
    let identity: IosOwnProfileIdentity
    let strings: OwnProfileStrings
    /// Destinations; a card without one is plain text. Someone else's profile opens only some of them.
    var select: ((OwnProfileStat) -> Void)?
    var enabled: (OwnProfileStat) -> Bool = { _ in true }
    /// Only the owner keeps the rank card without a place: it is their way into the leaderboard.
    var ownRank = false

    var body: some View {
        ScrollView(.horizontal) {
            HStack(spacing: 8) {
                if let weeks = identity.streakWeeks?.intValue { streak(weeks) }
                if identity.rank != nil || ownRank { rankCard(identity.rank?.int32Value) }
                card(identity.checkIns, "profile_stat_check_ins", "globe")
                if let wantToTry = identity.wantToTry?.int32Value {
                    card(wantToTry, "profile_stat_want_to_try", "bookmark", opens: .wantToTry)
                }
                if let favorites = identity.favorites?.int32Value {
                    card(favorites, "profile_stat_favorites", "heart", opens: .favorites)
                }
                card(identity.shops, "profile_stat_shops", "storefront", opens: .shops)
                card(identity.roasters, "profile_stat_roasters", "cup.and.saucer", opens: .roasters)
            }
            .padding(.horizontal, 16)
        }
        .scrollIndicators(.hidden)
    }

    private func streak(_ weeks: Int) -> some View {
        let unit = strings.weeks(weeks)
        return tappable(.streak) {
            content(weeks.formatted(), unit, weeks > 0 ? "flame.fill" : "flame", highlighted: weeks > 0)
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(String(format: strings["profile_stat_streak_description"], weeks, unit))
        }
        .accessibilityHint(select == nil ? "" : strings["profile_streak_open"])
    }

    /// The place stands on a medal beside the city it was won in; without a city or a place it is an ordinary card.
    private func rankCard(_ rank: Int32?) -> some View {
        tappable(.rank) { rankLabel(rank).accessibilityElement(children: .combine) }
            .accessibilityHint(select == nil ? "" : strings["profile_leaderboard_open"])
    }

    @ViewBuilder
    private func rankLabel(_ rank: Int32?) -> some View {
        if let rank, let city = identity.city, !city.isEmpty {
            surface {
                HStack(spacing: 8) {
                    ProfileRankMedal(rank: Int(rank))
                    VStack(spacing: 2) {
                        Text(city).font(CoffeePeekNativeStyle.font(.headline, weight: "Bold"))
                        Text(strings["profile_stat_rank"]).font(CoffeePeekNativeStyle.font(.caption))
                            .foregroundStyle(CoffeePeekNativeStyle.secondary)
                    }
                }
                .padding(.leading, 10).padding(.trailing, 14)
            }
        } else {
            content(rank?.formatted(), strings[rank == nil ? "profile_leaderboard_title" : "profile_stat_rank"], "trophy")
        }
    }

    @ViewBuilder
    private func tappable(_ stat: OwnProfileStat?, @ViewBuilder label: () -> some View) -> some View {
        if let stat, let select, enabled(stat) {
            Button { select(stat) } label: { label() }.buttonStyle(.plain)
        } else {
            label()
        }
    }

    private func card(_ value: Int32, _ key: String, _ symbol: String, opens stat: OwnProfileStat? = nil) -> some View {
        tappable(stat) { content(value.formatted(), strings[key], symbol).accessibilityElement(children: .combine) }
    }

    private func content(_ value: String?, _ label: String, _ symbol: String, highlighted: Bool = false) -> some View {
        surface(highlighted: highlighted) {
            VStack(spacing: 2) {
                // Without a number an invisible character still gives the row its height, so all cards stay equal.
                HStack(spacing: value == nil ? 0 : 5) {
                    Image(systemName: symbol).font(.system(size: 17)).accessibilityHidden(true)
                    Text(value ?? "\u{200B}").font(CoffeePeekNativeStyle.font(.headline, weight: "Bold")).accessibilityHidden(value == nil)
                }
                Text(label).font(CoffeePeekNativeStyle.font(.caption))
                    .foregroundStyle(highlighted ? CoffeePeekNativeStyle.onAccent : CoffeePeekNativeStyle.secondary)
            }
            .padding(.horizontal, 14)
        }
    }

    private func surface(highlighted: Bool = false, @ViewBuilder content: () -> some View) -> some View {
        let shape = RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusBlock)
        return content()
            .lineLimit(1)
            .foregroundStyle(highlighted ? CoffeePeekNativeStyle.onAccent : CoffeePeekNativeStyle.foreground)
            .padding(.vertical, 10)
            .frame(minWidth: 72)
            .background(highlighted ? CoffeePeekNativeStyle.accent : CoffeePeekNativeStyle.surface, in: shape)
            .overlay {
                shape.strokeBorder(highlighted ? CoffeePeekNativeStyle.accent : CoffeePeekNativeStyle.border).allowsHitTesting(false)
            }
            .contentShape(shape)
    }
}

@MainActor
func ownProfilePreviewIdentity(name: String = "@CoffeePeek", about: String? = nil, city: String? = "Minsk",
                               streakWeeks: Int32 = 12, rank: Int32? = 20, favorites: Int32? = 8) -> IosOwnProfileIdentity {
    let socials = city == nil ? [] : [IosProfileSocial(network: "Instagram", username: "coffeepeek",
        url: "https://www.instagram.com/coffeepeek", icon: UIImage(systemName: "camera")!)]
    return IosOwnProfileIdentity(name: name, about: about, avatar: nil, checkIns: 13, shops: 4, roasters: 2, followers: 18,
        canOpenFollowers: true, following: KotlinInt(int: 4), city: city, socials: socials,
        streakWeeks: KotlinInt(int: streakWeeks), rank: rank.map { KotlinInt(int: $0) }, wantToTry: KotlinInt(int: 14),
        favorites: favorites.map { KotlinInt(int: $0) })
}

@MainActor
private func profileStatCardsPreview(languageTag: String) -> some View {
    VStack(spacing: 12) {
        CoffeePeekProfileStatCards(identity: ownProfilePreviewIdentity(), strings: OwnProfileStrings(languageTag: languageTag), select: { _ in })
        CoffeePeekProfileStatCards(identity: ownProfilePreviewIdentity(city: nil, streakWeeks: 0, favorites: nil),
            strings: OwnProfileStrings(languageTag: languageTag))
        CoffeePeekProfileStatCards(identity: ownProfilePreviewIdentity(rank: nil), strings: OwnProfileStrings(languageTag: languageTag),
            select: { _ in }, ownRank: true)
    }.padding(.vertical).foregroundStyle(CoffeePeekNativeStyle.foreground).background(CoffeePeekNativeStyle.background)
}
#Preview("Profile stat cards light") { profileStatCardsPreview(languageTag: "ru").preferredColorScheme(.light) }
#Preview("Profile stat cards dark") { profileStatCardsPreview(languageTag: "be").preferredColorScheme(.dark) }

struct OwnProfileTabs: View {
    let selection: OwnProfileTab
    let strings: OwnProfileStrings
    let select: (OwnProfileTab) -> Void
    var equalWidth = false
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    var body: some View {
        if equalWidth && !dynamicTypeSize.isAccessibilitySize {
            HStack(spacing: 0) {
                ForEach(OwnProfileTab.allCases) { tab in tabButton(tab, fillsWidth: true) }
            }
        } else {
            ScrollView(.horizontal) {
                HStack(spacing: 16) {
                    ForEach(OwnProfileTab.allCases) { tab in tabButton(tab, fillsWidth: false) }
                }
            }
            .scrollIndicators(.hidden)
        }
    }

    private func tabButton(_ tab: OwnProfileTab, fillsWidth: Bool) -> some View {
        Button { select(tab) } label: {
            VStack(spacing: 8) {
                if equalWidth {
                    Text(strings[tab.rawValue])
                        .font(CoffeePeekNativeStyle.font(.callout, weight: selection == tab ? "SemiBold" : "Regular"))
                        .foregroundStyle(selection == tab ? CoffeePeekNativeStyle.foreground : CoffeePeekNativeStyle.secondary)
                        .fixedSize(horizontal: !fillsWidth, vertical: false)
                        .frame(maxWidth: fillsWidth ? .infinity : nil)
                } else {
                    Text(strings[tab.rawValue]).fixedSize(horizontal: true, vertical: false)
                }
                Capsule().fill(selection == tab ? CoffeePeekNativeStyle.accent : .clear).frame(height: 2)
            }
            .frame(minHeight: 48, alignment: .center)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(selection == tab ? .isSelected : [])
    }
}

struct OwnProfileRetry: View {
    let message: String
    let strings: OwnProfileStrings
    let retry: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(message).foregroundStyle(CoffeePeekNativeStyle.secondary)
            Button(strings["profile_retry_full"], action: retry)
                .frame(minHeight: 44)
                .tint(CoffeePeekNativeStyle.foreground)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

typealias ProfileImageLoader = (String, @escaping (UIImage?) -> Void) -> IosOwnProfileObservation?

func profileImageLoader(_ profile: IosOwnProfile?) -> ProfileImageLoader {
    { url, receive in profile?.loadImage(url: url, onImage: receive) }
}

struct OwnProfileImage: View {
    @Environment(\.scenePhase) private var scenePhase
    let url: String?
    let symbol: String?
    let fits: Bool
    let fallbackUrl: String?
    let loadImage: ProfileImageLoader
    @State private var image: UIImage?
    @State private var observation: IosOwnProfileObservation?
    @State private var fallbackObservation: IosOwnProfileObservation?
    @State private var fallbackRequest: UUID?
    @State private var requested: UUID?
    @State private var hasShownPrimary = false
    @State private var usesFallback = false
    @State private var visible = false

    private struct Sources: Equatable {
        let preview: String?
        let fallback: String?
    }

    private var sources: Sources { Sources(preview: url, fallback: fallbackUrl) }

    init(url: String?, profile: IosOwnProfile?, symbol: String? = nil, fits: Bool = false) {
        self.init(url: url, symbol: symbol, fits: fits, loadImage: profileImageLoader(profile))
    }

    init(url: String?, symbol: String? = nil, fits: Bool = false, fallbackUrl: String? = nil,
         loadImage: @escaping ProfileImageLoader) {
        self.url = url
        self.symbol = symbol
        self.fits = fits
        self.fallbackUrl = fallbackUrl
        self.loadImage = loadImage
    }

    var body: some View {
        GeometryReader { geometry in
            Group {
                if let image {
                    Image(uiImage: image).resizable().aspectRatio(contentMode: fits ? .fit : .fill)
                        .frame(width: geometry.size.width, height: geometry.size.height)
                } else if let symbol {
                    CoffeePeekNativeStyle.surface.overlay {
                        Image(systemName: symbol).foregroundStyle(CoffeePeekNativeStyle.secondary)
                    }
                } else {
                    CoffeePeekPhotoPlaceholder()
                }
            }
            .clipped()
        }
        .accessibilityHidden(true)
        .onAppear {
            visible = true
            load()
        }
        .onChange(of: sources) { _, _ in load() }
        .onChange(of: scenePhase == .background) { _, _ in load() }
        .onDisappear {
            visible = false
            cancel()
        }
    }

    private func load() {
        cancel()
        guard visible, scenePhase != .background else { return }
        let primary = url.flatMap { $0.isEmpty ? nil : $0 } ?? fallbackUrl
        guard let primary, !primary.isEmpty else { return }
        let request = UUID()
        requested = request
        let handle = loadImage(primary) { next in
            guard requested == request, !usesFallback else { return }
            image = next
            if next != nil {
                hasShownPrimary = true
            } else if !hasShownPrimary, let fallbackUrl, !fallbackUrl.isEmpty, fallbackUrl != primary {
                usesFallback = true
                observation?.cancel()
                observation = nil
                loadFallback(fallbackUrl, request: request)
            }
        }
        if usesFallback { handle?.cancel() } else { observation = handle }
    }

    private func loadFallback(_ url: String, request: UUID) {
        let fallback = UUID()
        fallbackRequest = fallback
        fallbackObservation = loadImage(url) { next in
            if requested == request && fallbackRequest == fallback { image = next }
        }
    }

    private func cancelFallback() {
        fallbackRequest = nil
        fallbackObservation?.cancel()
        fallbackObservation = nil
    }

    private func cancel() {
        requested = nil
        image = nil
        observation?.cancel()
        cancelFallback()
        observation = nil
        hasShownPrimary = false
        usesFallback = false
    }
}

struct CoffeePeekPhotoPlaceholder: View {
    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        GeometryReader { geometry in
            let dark = colorScheme == .dark
            Text(verbatim: "COFFEEPEEK")
                .font(CoffeePeekNativeStyle.font(size: min(28, max(7, geometry.size.width * 0.15)), weight: "Bold"))
                .lineLimit(1)
                .minimumScaleFactor(0.5)
                .foregroundStyle(dark ? Color.black : Color.white)
                .padding(.horizontal, 2)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(dark ? Color.white : Color.black)
        }
    }
}

#Preview("Photo placeholder light") {
    CoffeePeekPhotoPlaceholder().frame(width: 150, height: 150).preferredColorScheme(.light)
}

#Preview("Photo placeholder dark") {
    CoffeePeekPhotoPlaceholder().frame(width: 150, height: 150).preferredColorScheme(.dark)
}

#Preview("Own profile header light") {
    OwnProfileHeader(identity: ownProfilePreviewIdentity(name: "Anna Coffee", about: "Кофе и прогулки"),
        strings: OwnProfileStrings(languageTag: "ru"), profile: nil, select: { _ in })
    .padding()
    .foregroundStyle(CoffeePeekNativeStyle.foreground)
    .background(CoffeePeekNativeStyle.background)
    .preferredColorScheme(.light)
}

#Preview("Own profile header dark") {
    OwnProfileHeader(identity: ownProfilePreviewIdentity(name: "Anna Coffee", about: "Кава і прагулкі"),
        strings: OwnProfileStrings(languageTag: "be"), profile: nil, select: { _ in })
    .padding()
    .foregroundStyle(CoffeePeekNativeStyle.foreground)
    .background(CoffeePeekNativeStyle.background)
    .preferredColorScheme(.dark)
}

#Preview("Profile statistics narrow light") {
    OwnProfileHeader(identity: ownProfilePreviewIdentity(city: nil),
        strings: OwnProfileStrings(languageTag: "ru"), profile: nil, select: { _ in })
        .padding(16).frame(width: 320)
        .foregroundStyle(CoffeePeekNativeStyle.foreground).background(CoffeePeekNativeStyle.background)
        .preferredColorScheme(.light)
}

#Preview("Profile statistics large dark") {
    OwnProfileHeader(identity: ownProfilePreviewIdentity(city: nil),
        strings: OwnProfileStrings(languageTag: "be"), profile: nil, select: { _ in })
        .padding(16).frame(width: 320).dynamicTypeSize(.accessibility2)
        .foregroundStyle(CoffeePeekNativeStyle.foreground).background(CoffeePeekNativeStyle.background)
        .preferredColorScheme(.dark)
}

@MainActor
private func publicProfileHeaderPreview(languageTag: String) -> some View {
    OwnProfileHeader(identity: ownProfilePreviewIdentity(about: "Coffee · Кофе · Кава"),
        strings: OwnProfileStrings(languageTag: languageTag), profile: nil, select: { _ in },
        enabled: { $0 == .followers || $0 == .following })
        .padding(16).frame(width: 320)
        .foregroundStyle(CoffeePeekNativeStyle.foreground).background(CoffeePeekNativeStyle.background)
}

#Preview("Public profile header light") {
    publicProfileHeaderPreview(languageTag: "ru").preferredColorScheme(.light)
}

#Preview("Public profile header dark") {
    publicProfileHeaderPreview(languageTag: "be").preferredColorScheme(.dark)
}

#Preview("Public profile header large light") {
    publicProfileHeaderPreview(languageTag: "ru")
        .dynamicTypeSize(.accessibility2).preferredColorScheme(.light)
}

#Preview("Public profile header large dark") {
    publicProfileHeaderPreview(languageTag: "be")
        .dynamicTypeSize(.accessibility2).preferredColorScheme(.dark)
}

#Preview("Profile tabs light") {
    OwnProfileTabs(selection: .checkIns, strings: OwnProfileStrings(languageTag: "ru"), select: { _ in }, equalWidth: true)
        .padding().background(CoffeePeekNativeStyle.background).preferredColorScheme(.light)
}

#Preview("Profile tabs dark") {
    OwnProfileTabs(selection: .collections, strings: OwnProfileStrings(languageTag: "be"), select: { _ in }, equalWidth: true)
        .padding().background(CoffeePeekNativeStyle.background).preferredColorScheme(.dark)
}
