import ComposeApp
import SwiftUI
import UIKit

struct OwnershipNativeOverview: View {
    let state: IosOwnershipState
    let tab: Bool
    let strings: OwnershipNativeStrings
    let send: (OwnershipNativeIntent) -> Void
    let imageLoader: CoffeePeekCardImageLoader
    let qrLink: (String) -> String?
    let shareQr: (UIImage, String) -> Void
    @State private var qr: IosOwnershipBusiness?

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            if !tab {
                Text(strings["ownership_claims"]).font(CoffeePeekNativeStyle.font(.title3))
                if state.claims.isEmpty { Text(strings["ownership_empty"]) }
                ForEach(state.claims, id: \.id) { claim in
                    Button { send(.claim(claim.id)) } label: {
                        VStack(alignment: .leading, spacing: 8) {
                            Text(claim.title).font(CoffeePeekNativeStyle.font(.headline))
                            Text(strings.status(claim.status))
                            Text(strings[claim.access ? "ownership_access_yes" : "ownership_access_no"]).font(CoffeePeekNativeStyle.font(.caption))
                        }.frame(maxWidth: .infinity, alignment: .leading).padding(12)
                            .background(CoffeePeekNativeStyle.surface, in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusPhoto))
                    }.buttonStyle(.plain)
                }
                pager(page: Int(state.claimsPage), next: state.claimsNext) { send(.claimsPage($0)) }
            }
            Text(strings["ownership_shops"]).font(CoffeePeekNativeStyle.font(.title3))
            businesses("CoffeeShop")
            if state.businesses.contains(where: { $0.kind == "Roaster" }) {
                Text(strings["ownership_roasters"]).font(CoffeePeekNativeStyle.font(.title3))
                businesses("Roaster")
                pager(page: Int(state.roastersPage), next: state.roastersNext) { send(.roastersPage($0)) }
            }
        }
        .sheet(isPresented: Binding(get: { qr != nil }, set: { if !$0 { qr = nil } })) {
            if let shop = qr, let link = qrLink(shop.id) {
                OwnershipNativeQrSheet(name: shop.title, link: link, strings: strings, share: { shareQr($0, shop.title) })
            }
        }
        .onChange(of: state.generation) { _, _ in qr = nil }
    }
    @ViewBuilder private func businesses(_ kind: String) -> some View {
        let items = state.businesses.filter { $0.kind == kind }
        if items.isEmpty { Text(strings["ownership_empty"]).foregroundStyle(CoffeePeekNativeStyle.secondary) }
        ForEach(items, id: \.id) { business in
            if tab {
                Button { send(.business(kind, business.id)) } label: {
                    VStack(alignment: .leading, spacing: 8) {
                        CoffeePeekCardImage(url: business.cover, symbol: nil, loadImage: imageLoader)
                            .frame(height: kind == "CoffeeShop" ? 180 : 120).clipped()
                        Text(business.title).font(CoffeePeekNativeStyle.font(.headline))
                        if let address = business.address, !address.isEmpty { Text(address).font(CoffeePeekNativeStyle.font(.callout)).foregroundStyle(CoffeePeekNativeStyle.secondary) }
                    }.frame(maxWidth: .infinity, alignment: .leading).padding(12)
                        .background(CoffeePeekNativeStyle.surface, in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusBlock))
                }.buttonStyle(.plain)
                if kind == "CoffeeShop" {
                    shopActions(business)
                }
            } else {
                CoffeePeekNativeActionButton(title: business.title) { send(.business(kind, business.id)) }
            }
        }
    }
    private func shopActions(_ business: IosOwnershipBusiness) -> some View {
        VStack(spacing: 8) {
            CoffeePeekNativeActionButton(title: strings.shelf(.title), primary: false) {
                send(.shelf(business.id, "open", "", state.generation))
            }
            if qrLink(business.id) != nil {
                Button(strings["ownership_checkin_qr_action"]) { qr = business }
                    .buttonStyle(.bordered).frame(maxWidth: .infinity)
            }
        }
    }
    @ViewBuilder private func pager(page: Int, next: Bool, change: @escaping (Int) -> Void) -> some View {
        if page > 1 || next {
            HStack {
                Button(strings["ownership_previous"]) { change(page - 1) }.disabled(page <= 1)
                Spacer()
                Button(strings["ownership_next"]) { change(page + 1) }.disabled(!next)
            }.buttonStyle(.bordered)
        }
    }
}

@MainActor
private func ownershipOverviewPreview() -> some View {
    ScrollView { OwnershipNativeOverview(state: ownershipPreviewState(), tab: false, strings: OwnershipNativeStrings("ru"),
        send: { _ in }, imageLoader: { _, _ in nil }, qrLink: { _ in nil }, shareQr: { _, _ in }).padding() }
        .foregroundStyle(CoffeePeekNativeStyle.foreground).background(CoffeePeekNativeStyle.background)
}
#Preview("My business light") { ownershipOverviewPreview().preferredColorScheme(.light) }
#Preview("My business dark") { ownershipOverviewPreview().preferredColorScheme(.dark) }


struct OwnershipNativeShelfHost: View {
    @ObservedObject var model: OwnershipNativeModel

    var body: some View {
        if let shelf = model.state.shelf, model.state.signedIn {
            let generation = model.state.generation
            OwnershipNativeShelfSheet(shelf: shelf, strings: model.strings) { action, value in
                model.send(.shelf(shelf.shopId, action, value, generation))
            }
            .id("\(generation):\(shelf.shopId)")
            .interactiveDismissDisabled()
        }
    }
}

private struct OwnershipNativeShelfSheet: View {
    let shelf: IosOwnerShelf
    let strings: OwnershipNativeStrings
    let send: (String, String) -> Void
    @State private var confirmation: String?
    @State private var showConfirmation = false
    @FocusState private var searchFocused: Bool

    private var canEdit: Bool {
        shelf.loaded && !shelf.loading && !shelf.busy &&
            !["Conflict", "SignedOut", "NotFound"].contains(shelf.problem ?? "")
    }

    var body: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 16) {
                feedback
                if shelf.loaded {
                    packs
                    searchSection
                }
            }
            .padding(16)
        }
        .scrollDismissesKeyboard(.interactively)
        .safeAreaInset(edge: .top, spacing: 0) { header }
        .safeAreaInset(edge: .bottom, spacing: 0) { footer }
        .font(CoffeePeekNativeStyle.font(.callout))
        .foregroundStyle(CoffeePeekNativeStyle.foreground)
        .tint(CoffeePeekNativeStyle.accent)
        .background(CoffeePeekNativeStyle.background)
        .alert(strings.shelf(.discardTitle), isPresented: $showConfirmation) {
            Button(strings.shelf(confirmation == "reload" ? .reload : .discard), role: .destructive) {
                if let action = confirmation { send(action, "") }
                confirmation = nil
            }
            Button(strings.shelf(.cancel), role: .cancel) { confirmation = nil }
        } message: { Text(strings.shelf(.discardHint)) }
    }

    private var header: some View {
        HStack {
            VStack(alignment: .leading, spacing: 4) {
                Text(strings.shelf(.title)).font(CoffeePeekNativeStyle.font(.title3))
                    .accessibilityAddTraits(.isHeader)
                Text(shelf.title).foregroundStyle(CoffeePeekNativeStyle.secondary)
            }
            Spacer()
            Button { confirmIfDirty("close") } label: {
                Image(systemName: "xmark")
                    .frame(width: 44, height: 44)
            }
            .buttonStyle(.plain)
            .accessibilityLabel(strings.shelf(.close))
            .disabled(shelf.busy)
        }
        .padding(16)
        .background(CoffeePeekNativeStyle.background)
    }

    private var footer: some View {
        CoffeePeekNativeActionButton(title: strings.shelf(.save), busy: shelf.busy,
            enabled: shelf.dirty && canEdit) {
            searchFocused = false
            send("save", "")
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 8)
        .background(CoffeePeekNativeStyle.background)
    }

    @ViewBuilder private var feedback: some View {
        if shelf.loading {
            CoffeePeekNativeLoader(label: strings.shelf(.loading), size: 32, showsLabel: true)
                .frame(maxWidth: .infinity)
        }
        if shelf.saved {
            Text(strings.shelf(.saved)).foregroundStyle(CoffeePeekNativeStyle.secondaryAccent)
        }
        if let problem = shelf.problem {
            VStack(alignment: .leading, spacing: 8) {
                Text(strings.shelf(problemKey(problem)))
                recovery(for: problem)
            }
            .padding(12)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(CoffeePeekNativeStyle.surface, in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusPhoto))
        }
    }

    @ViewBuilder private func recovery(for problem: String) -> some View {
        if problem == "Conflict" || (!shelf.loaded && !["NotFound", "SignedOut"].contains(problem)) {
            CoffeePeekNativeActionButton(title: strings.shelf(problem == "Conflict" ? .reload : .retry),
                primary: false, enabled: !shelf.loading && !shelf.busy) { confirmIfDirty("reload") }
        }
    }

    @ViewBuilder private var packs: some View {
        if shelf.items.isEmpty {
            Text(strings.shelf(.empty)).foregroundStyle(CoffeePeekNativeStyle.secondary)
        }
        ForEach(shelf.items, id: \.key) { pack in
            VStack(alignment: .leading, spacing: 6) {
                Toggle(isOn: Binding(get: { pack.available }, set: { value in
                    if value != pack.available { send("toggle", pack.key) }
                })) {
                    VStack(alignment: .leading, spacing: 4) {
                        packLabel(pack)
                        Text(strings.shelf(pack.available ? .available : .outOfStock)).font(CoffeePeekNativeStyle.font(.caption))
                            .foregroundStyle(CoffeePeekNativeStyle.secondary)
                    }
                }
                Button(strings.shelf(.remove), role: .destructive) { send("remove", pack.key) }
                    .frame(minHeight: 44)
            }
            .padding(12)
            .background(CoffeePeekNativeStyle.surface, in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusPhoto))
        }
        .disabled(!canEdit)
    }

    private var searchSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(strings.shelf(.addHeading)).font(CoffeePeekNativeStyle.font(.headline)).accessibilityAddTraits(.isHeader)
            TextField(strings.shelf(.query), text: Binding(get: { shelf.query }, set: { send("query", $0) }))
                .textFieldStyle(.roundedBorder)
                .submitLabel(.search)
                .focused($searchFocused)
                .onSubmit(search)
            CoffeePeekNativeActionButton(title: strings.shelf(.search), primary: false, busy: shelf.searching,
                enabled: canEdit,
                action: search)
            searchResults
        }
        .disabled(!canEdit)
    }

    @ViewBuilder private var searchResults: some View {
        if shelf.searchFailed {
            Text(strings.shelf(.searchFailed)).foregroundStyle(CoffeePeekNativeStyle.secondary)
        } else if shelf.searched && !shelf.searching && !shelf.hasNext && shelf.results.isEmpty {
            Text(strings.shelf(.noResults)).foregroundStyle(CoffeePeekNativeStyle.secondary)
        }
        ForEach(shelf.results, id: \.key) { pack in
            Button { send("add", pack.key) } label: {
                HStack {
                    packLabel(pack)
                    Spacer()
                    Image(systemName: "plus.circle").accessibilityHidden(true)
                }
                .frame(minHeight: 44)
            }
            .buttonStyle(.plain)
            .accessibilityHint(strings.shelf(.addHeading))
        }
        if shelf.hasNext {
            CoffeePeekNativeActionButton(title: strings.shelf(.more), primary: false,
                busy: shelf.searching) { send("next", "") }
        }
    }

    private func packLabel(_ pack: IosOwnerPack) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(pack.name).font(CoffeePeekNativeStyle.font(.headline))
            Text(strings.shelfWeight(pack.weight)).foregroundStyle(CoffeePeekNativeStyle.secondary)
        }
    }

    private func search() {
        guard !shelf.searching, canEdit else { return }
        searchFocused = false
        send("search", "")
    }

    private func confirmIfDirty(_ action: String) {
        if shelf.dirty {
            confirmation = action
            showConfirmation = true
        } else {
            send(action, "")
        }
    }

    private func problemKey(_ problem: String) -> OwnershipShelfString {
        switch problem {
        case "Conflict": .conflict
        case "Validation": .validation
        case "NotFound": .notFound
        case "SignedOut": .signedOut
        default: .unavailable
        }
    }
}


@MainActor
private func ownershipShelfPreview() -> some View {
    let coffee = IosOwnerPack(slug: "preview-coffee", name: "Colombia", weight: 250, available: true, key: "preview-coffee:250")
    let shelf = IosOwnerShelf(shopId: "preview-shop", title: "CoffeePeek", loading: false, busy: false,
        loaded: true, dirty: true, saved: false, searching: false, hasNext: false, searched: false,
        problem: nil, searchFailed: false, items: [coffee], results: [], query: "")
    return OwnershipNativeShelfSheet(shelf: shelf, strings: OwnershipNativeStrings("ru"), send: { _, _ in })
}

#Preview("Owner shelf light") { ownershipShelfPreview().preferredColorScheme(.light) }
#Preview("Owner shelf dark") { ownershipShelfPreview().preferredColorScheme(.dark) }
