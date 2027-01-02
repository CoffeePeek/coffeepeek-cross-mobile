import ComposeApp
import SwiftUI
import UIKit

@MainActor
func makeLeaderboardController(source: IosLeaderboard) -> UIViewController {
    UIHostingController(rootView: LeaderboardNativeHost(source: source))
}

private struct LeaderboardNativeHost: View {
    @StateObject private var model: LeaderboardNativeModel

    init(source: IosLeaderboard) { _model = StateObject(wrappedValue: LeaderboardNativeModel(source: source)) }

    var body: some View {
        LeaderboardNativeContent(state: model.state, strings: model.strings, actions: model.actions)
            .onAppear(perform: model.observe)
            .onDisappear(perform: model.stop)
    }
}

/// UIKit keeps the controller in the stack, so Back returns to the same place of the list.
@MainActor
private final class LeaderboardNativeModel: ObservableObject {
    @Published private(set) var state: IosLeaderboardState
    @Published private(set) var strings: OwnProfileStrings
    private let source: IosLeaderboard
    private var observation: IosOwnProfileObservation?

    init(source: IosLeaderboard) {
        self.source = source
        state = source.current()
        strings = OwnProfileStrings(languageTag: source.languageTag())
    }

    isolated deinit {
        observation?.cancel()
        source.close()
    }

    var actions: LeaderboardNativeActions {
        LeaderboardNativeActions(back: source.back, city: { [source] in source.selectCity(inCity: $0) },
            period: { [source] in source.selectPeriod(key: $0) }, retry: source.retry,
            open: { [source] in source.openUser(slug: $0) },
            loadImage: { [source] url, receive in source.loadImage(url: url, onImage: receive) })
    }

    func observe() {
        guard observation == nil else { return }
        observation = source.observe(onState: { [weak self] in self?.state = $0 },
            onLanguage: { [weak self] in self?.strings = OwnProfileStrings(languageTag: $0) })
    }

    func stop() {
        observation?.cancel()
        observation = nil
    }
}

private struct LeaderboardNativeActions {
    var back: () -> Void = {}
    var city: (Bool) -> Void = { _ in }
    var period: (String) -> Void = { _ in }
    var retry: () -> Void = {}
    var open: (String) -> Void = { _ in }
    var loadImage: ProfileImageLoader = { _, _ in nil }
}

private struct LeaderboardNativeContent: View {
    let state: IosLeaderboardState
    let strings: OwnProfileStrings
    let actions: LeaderboardNativeActions

    var body: some View {
        VStack(spacing: 0) {
            CoffeePeekNativeNavigationHeader(title: strings["profile_leaderboard_title"], backLabel: strings["profile_back"],
                back: actions.back)
            ScrollView {
                LazyVStack(spacing: 8) {
                    heading.padding(.bottom, 8)
                    people
                }
                .padding(.horizontal, 16).padding(.bottom, 16)
            }
            .accessibilityIdentifier("leaderboard")
        }
        .safeAreaInset(edge: .bottom, spacing: 0) { pinnedMe }
        .font(CoffeePeekNativeStyle.font(.body))
        .foregroundStyle(CoffeePeekNativeStyle.foreground)
        .tint(CoffeePeekNativeStyle.foreground)
        .background(CoffeePeekNativeStyle.background.ignoresSafeArea())
    }

    private var heading: some View {
        VStack(spacing: 16) {
            Text(strings["profile_leaderboard_rule"]).font(CoffeePeekNativeStyle.font(.callout))
                .foregroundStyle(CoffeePeekNativeStyle.secondary)
                .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                .padding(.horizontal, 24)
            LeaderboardNativeFilters(state: state, strings: strings, city: actions.city, period: actions.period)
        }
    }

    @ViewBuilder
    private var people: some View {
        if state.failed {
            message(strings["profile_leaderboard_failed"]) {
                CoffeePeekNativeActionButton(title: strings["profile_retry_full"], enabled: true, action: actions.retry)
            }
        } else if let people = state.people {
            if people.isEmpty {
                message(strings["profile_leaderboard_empty_title"]) {
                    Text(strings["profile_leaderboard_empty_message"]).foregroundStyle(CoffeePeekNativeStyle.secondary)
                        .multilineTextAlignment(.center)
                }
            }
            ForEach(Array(people.enumerated()), id: \.offset) { row($0.element, isMe: $0.element.slug == state.mySlug) }
        } else {
            CoffeePeekNativeLoader(label: strings["profile_leaderboard_loading"], size: 24)
                .frame(maxWidth: .infinity, minHeight: 140)
        }
    }

    private func message(_ title: String, @ViewBuilder detail: () -> some View) -> some View {
        VStack(spacing: 12) {
            Text(title).font(CoffeePeekNativeStyle.font(.headline)).multilineTextAlignment(.center)
            detail()
        }.frame(maxWidth: .infinity).padding(.horizontal, 24).padding(.top, 32)
    }

    /// The reader's own place when it is beyond the list.
    @ViewBuilder
    private var pinnedMe: some View {
        if let me = state.pinnedMe {
            VStack(spacing: 0) {
                Rectangle().fill(CoffeePeekNativeStyle.border).frame(height: 1)
                row(me, isMe: true).padding(.horizontal, 16).padding(.vertical, 8)
            }.background(CoffeePeekNativeStyle.background.ignoresSafeArea(edges: .bottom))
        }
    }

    private func row(_ person: IosLeaderboardPerson, isMe: Bool) -> some View {
        LeaderboardNativePersonCard(person: person, period: state.period, isMe: isMe, strings: strings,
            loadImage: actions.loadImage) { actions.open(person.slug) }
    }
}

/// The city of the profile or everyone, and the period; large text puts them on separate lines.
private struct LeaderboardNativeFilters: View {
    let state: IosLeaderboardState
    let strings: OwnProfileStrings
    let city: (Bool) -> Void
    let period: (String) -> Void
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    var body: some View {
        let layout = dynamicTypeSize.isAccessibilitySize ? AnyLayout(VStackLayout(spacing: 8)) : AnyLayout(HStackLayout(spacing: 8))
        layout {
            Picker(strings["profile_leaderboard_title"], selection: Binding(get: { state.inCity }, set: { city($0) })) {
                if let name = state.city { Text(name).tag(true) }
                Text(strings["profile_leaderboard_everywhere"]).tag(false)
            }.pickerStyle(.segmented)
            periodMenu
        }
    }

    private var periodMenu: some View {
        let label = strings["profile_leaderboard_\(state.period)"]
        return Menu {
            Picker(label, selection: Binding(get: { state.period }, set: { period($0) })) {
                ForEach(["week", "month", "all_time"], id: \.self) { Text(strings["profile_leaderboard_\($0)"]).tag($0) }
            }
        } label: {
            HStack(spacing: 6) {
                Text(label).font(CoffeePeekNativeStyle.font(.callout, weight: "SemiBold")).lineLimit(1)
                Image(systemName: "chevron.down").font(.system(size: 13, weight: .semibold))
            }
            .padding(.horizontal, 14).frame(minHeight: 44)
            .background(CoffeePeekNativeStyle.surface, in: Capsule())
            .overlay { Capsule().strokeBorder(CoffeePeekNativeStyle.border).allowsHitTesting(false) }
        }
        .accessibilityLabel(String(format: strings["profile_leaderboard_period"], label))
    }
}

/// One place; the reader's own card is outlined.
private struct LeaderboardNativePersonCard: View {
    let person: IosLeaderboardPerson
    let period: String
    let isMe: Bool
    let strings: OwnProfileStrings
    let loadImage: ProfileImageLoader
    let open: () -> Void

    var body: some View {
        let shape = RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusBlock)
        Button(action: open) {
            HStack(spacing: 14) {
                OwnProfileImage(url: person.avatar, symbol: "person.crop.circle", loadImage: loadImage)
                    .frame(width: 56, height: 56).clipShape(Circle())
                VStack(alignment: .leading, spacing: 2) { name; score }.frame(maxWidth: .infinity, alignment: .leading)
                place
            }
            .padding(.horizontal, 14).padding(.vertical, 12)
            .background(CoffeePeekNativeStyle.surface, in: shape)
            .overlay {
                shape.strokeBorder(isMe ? CoffeePeekNativeStyle.accent : CoffeePeekNativeStyle.border, lineWidth: isMe ? 2 : 1)
                    .allowsHitTesting(false)
            }
            .contentShape(shape)
        }
        .buttonStyle(.plain).accessibilityElement(children: .combine).accessibilityHint(strings["profile_open_user"])
    }

    private var name: some View {
        HStack(alignment: .firstTextBaseline, spacing: 6) {
            Text(person.name).font(CoffeePeekNativeStyle.font(.headline, weight: "Bold")).lineLimit(1)
            if isMe { Text(strings["profile_leaderboard_you"]).font(CoffeePeekNativeStyle.font(.caption))
                .foregroundStyle(CoffeePeekNativeStyle.secondary).fixedSize() }
        }
    }

    private var score: some View {
        Text(String(format: strings["profile_leaderboard_score_\(period)"], strings.actions(Int(person.actions))))
            .font(CoffeePeekNativeStyle.font(.caption)).foregroundStyle(CoffeePeekNativeStyle.secondary)
            .multilineTextAlignment(.leading)
    }

    private var place: some View {
        let rank = Int(person.rank)
        return Group {
            if let metal = ProfileRankMedal.Metal.place(rank) {
                ProfileRankMedal(rank: rank, metal: metal)
            } else {
                Text(verbatim: "#\(rank)").font(CoffeePeekNativeStyle.font(.headline))
                    .foregroundStyle(CoffeePeekNativeStyle.secondary).fixedSize()
            }
        }.accessibilityElement(children: .ignore).accessibilityLabel(strings.count("profile_leaderboard_place", rank))
    }
}

@MainActor
private func leaderboardPreview(people: [(String, Int32)]?, failed: Bool = false) -> some View {
    let rows = people?.enumerated().map { index, person in
        IosLeaderboardPerson(rank: Int32(index + 1), name: person.0, avatar: nil, slug: person.0, actions: person.1)
    }
    let me = IosLeaderboardPerson(rank: 128, name: "@me", avatar: nil, slug: "me", actions: 1)
    return LeaderboardNativeContent(state: IosLeaderboardState(city: "Минск", inCity: true, period: "month", people: rows,
        mySlug: "@filter", pinnedMe: rows?.isEmpty == false ? me : nil, failed: failed),
        strings: OwnProfileStrings(languageTag: "ru"), actions: LeaderboardNativeActions())
}
#Preview("Leaderboard light") {
    leaderboardPreview(people: [("@latte", 42), ("@moka", 31), ("@raf", 12), ("@filter", 7)]).preferredColorScheme(.light)
}
#Preview("Leaderboard dark") {
    leaderboardPreview(people: [("@latte", 42), ("@moka", 31), ("@raf", 12), ("@filter", 7)]).preferredColorScheme(.dark)
}
#Preview("Leaderboard empty light") { leaderboardPreview(people: []).preferredColorScheme(.light) }
#Preview("Leaderboard failed dark") { leaderboardPreview(people: nil, failed: true).preferredColorScheme(.dark) }
