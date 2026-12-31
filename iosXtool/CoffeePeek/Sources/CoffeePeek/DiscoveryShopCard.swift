import ComposeApp
import SwiftUI

/// The Discovery owner supplies all display text and favorite state; images use shared authorized loading.
struct DiscoveryShopCard: View {
    let shop: IosDiscoveryShop
    let picker: Bool
    let compact: Bool
    let labels: [String: String]
    let actions: DiscoveryNativeActions
    var action = "open"
    var catalogDetails = true
    var showsOpenStatus = true
    var supportingText: String? = nil
    var detailsOnPhoto = false
    /// The picker's one action on a map card.
    var chooseTitle: String? = nil
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    var body: some View {
        Group {
            if picker || compact { row } else { card }
        }
        .foregroundStyle(CoffeePeekNativeStyle.foreground)
    }

    private var row: some View {
        VStack(spacing: 12) {
            rowContent
            if let chooseTitle {
                CoffeePeekNativeActionButton(title: chooseTitle) { actions.call("map-open", shop.id) }
            }
        }.padding(12).background(CoffeePeekNativeStyle.surface, in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusCard))
            .overlay { if !picker { RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusCard).strokeBorder(CoffeePeekNativeStyle.border, lineWidth: 1) } }
    }

    private var rowContent: some View {
        HStack(spacing: 8) {
            Button { actions.call(action, shop.id) } label: {
                HStack(spacing: 12) {
                    if picker {
                        photo.frame(width: 56, height: 56).clipShape(RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusBadge))
                    } else { photoStack }
                    VStack(alignment: .leading, spacing: picker ? 2 : 4) {
                        HStack(spacing: 8) {
                            Text(shop.title).font(CoffeePeekNativeStyle.font(.headline))
                                .lineLimit(picker && dynamicTypeSize.isAccessibilitySize ? 2 : 1)
                                .frame(maxWidth: .infinity, alignment: .leading)
                            if !picker { mapRating }
                        }
                        if picker { pickerDetails } else { mapDetails }
                    }.frame(maxWidth: .infinity, alignment: .leading)
                }.contentShape(Rectangle())
            }.buttonStyle(.plain)
            if !picker && action == "open" { favorite }
        }
    }

    /// Up to two more photos look out from behind the cover; a shop with one photo has no imitation of a stack.
    private var photoStack: some View {
        let shape = RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusPhoto)
        let behind = Array(zip(shop.photoUrls.dropFirst(), [4.0, 11.0]))
        return ZStack {
            ForEach(behind.reversed(), id: \.0) { url, tilt in
                CoffeePeekCardImage(url: url, symbol: nil, loadImage: actions.image)
                    .frame(width: 80, height: 80).clipShape(shape).rotationEffect(.degrees(tilt)).accessibilityHidden(true)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topTrailing)
            }
            photo.frame(width: 80, height: 80).clipShape(shape)
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: behind.isEmpty ? .center : .bottomLeading)
        }.frame(width: 92, height: 92)
    }

    private var mapRating: some View {
        HStack(spacing: 4) {
            if shop.detailsPending {
                Text(verbatim: "0.0 (00)").redacted(reason: .placeholder).accessibilityHidden(true)
            } else if let rating = shop.rating {
                Image(systemName: "star.fill").foregroundStyle(CoffeePeekNativeStyle.accent).accessibilityHidden(true)
                Text(rating).foregroundStyle(CoffeePeekNativeStyle.foreground)
                if let count = shop.decoration?.ratingCount, count > 0 { Text(verbatim: "(\(count))") }
            } else {
                Text(shop.detail ?? "—")
            }
        }
        .font(CoffeePeekNativeStyle.font(.caption, weight: "Medium"))
        .foregroundStyle(CoffeePeekNativeStyle.secondary).lineLimit(1).fixedSize()
    }

    /// The same single-line rows for every map card: unknown values keep their line, so the carousel never resizes.
    @ViewBuilder private var mapDetails: some View {
        HStack(spacing: 12) {
            Text([shop.kind, shop.decoration?.waveLabel].compactMap { $0 }.joined(separator: " · "))
            if let distance = shop.distance, !distance.isEmpty { Text(distance).fixedSize() }
        }
        .font(CoffeePeekNativeStyle.font(.small)).foregroundStyle(CoffeePeekNativeStyle.secondary).lineLimit(1)
        if shop.detailsPending {
            Text(verbatim: "00:00 – 00:00 000").font(CoffeePeekNativeStyle.font(.small)).lineLimit(1)
                .redacted(reason: .placeholder).accessibilityLabel(labels["loading"] ?? "")
        } else {
            Text(shop.hours ?? "—").font(CoffeePeekNativeStyle.font(.small)).lineLimit(1)
                .foregroundStyle(shop.open ? statusForeground : CoffeePeekNativeStyle.secondary)
        }
    }

    /// A long address is cut before the distance, which tells two branches apart.
    private var pickerDetails: some View {
        let address = shop.address.flatMap { $0.isEmpty ? nil : $0 }
        let distance = shop.distance.flatMap { $0.isEmpty ? nil : $0 }
        return Group {
            if dynamicTypeSize.isAccessibilitySize {
                VStack(alignment: .leading, spacing: 2) {
                    if let address { Text(address).lineLimit(3) }
                    if let distance { Text(distance) }
                }
            } else {
                HStack(spacing: 0) {
                    if let address { Text(address).lineLimit(1) }
                    if let distance { Text(address == nil ? distance : " · \(distance)").fixedSize() }
                }
            }
        }.font(CoffeePeekNativeStyle.font(.caption)).foregroundStyle(CoffeePeekNativeStyle.secondary)
    }

    private var card: some View {
        VStack(alignment: .leading, spacing: 0) {
            if detailsOnPhoto {
                captionedCover
                if hasDescriptionContent { descriptionContent }
            }
            else { cover; cardDetails }
        }
        .background(CoffeePeekNativeStyle.surface)
        .clipShape(RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusCard))
        .overlay { RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusCard).stroke(CoffeePeekNativeStyle.border, lineWidth: 1) }
    }

    private var cardDetails: some View {
        Button { actions.call(action, shop.id) } label: {
            VStack(alignment: .leading, spacing: 6) {
                ViewThatFits(in: .horizontal) {
                    HStack(spacing: 8) { title; Spacer(minLength: 0); status }
                    VStack(alignment: .leading, spacing: 8) { title; status }
                }
                if catalogDetails { brewMethods }
                details
                HStack(spacing: 6) {
                    Text(shop.kind)
                    if let wave = shop.decoration?.waveLabel {
                        Text("·")
                        Text(wave).fontWeight(.semibold)
                    }
                    Spacer()
                    Image(systemName: "chevron.right")
                }.font(CoffeePeekNativeStyle.font(.small)).foregroundStyle(CoffeePeekNativeStyle.secondary)
                if let supportingText, !supportingText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                    Text(supportingText).font(CoffeePeekNativeStyle.font(.body))
                        .fixedSize(horizontal: false, vertical: true).multilineTextAlignment(.leading).padding(.top, 4)
                }
            }.padding(.horizontal, 16).padding(.vertical, 12).frame(maxWidth: .infinity, alignment: .leading)
        }.buttonStyle(.plain)
    }

    private var cover: some View {
        Button { actions.call(action, shop.id) } label: { photo.aspectRatio(2, contentMode: .fit).clipped() }
            .buttonStyle(.plain)
            .overlay(alignment: .topLeading) { photoRating.padding(12) }
            .overlay(alignment: .topTrailing) { favorite.padding(8) }
            .overlay(alignment: .bottomLeading) { photoNewBadge.padding(12) }
            .overlay(alignment: .bottomTrailing) { if catalogDetails { roasterLogos.padding(12) } }
    }

    private var captionedCover: some View {
        Button { actions.call(action, shop.id) } label: {
            DiscoveryShopPhotoLayout {
                VStack(spacing: 0) {
                    HStack(alignment: .top) {
                        VStack(alignment: .leading, spacing: 4) { photoRating; photoNewBadge }
                        Spacer(minLength: 56)
                    }.frame(minHeight: 44, alignment: .topLeading).padding(12)
                    Spacer(minLength: 0)
                    photoMetadata
                }.contentShape(Rectangle())
            }.background { captionedPhotoBackground }.clipped()
        }.buttonStyle(.plain).overlay(alignment: .topTrailing) { favorite.padding(12) }
    }

    private var captionedPhotoBackground: some View {
        GeometryReader { geometry in
            photo.frame(width: geometry.size.width, height: geometry.size.height).clipped().accessibilityHidden(true)
        }
    }

    private var photoMetadata: some View {
        Group {
            if dynamicTypeSize.isAccessibilitySize {
                VStack(alignment: .leading, spacing: 8) {
                    photoMainInfo
                    if showsOpenStatus { statusBadge(onPhoto: true).frame(maxWidth: .infinity, alignment: .trailing) }
                }
            } else {
                HStack(alignment: .bottom, spacing: 8) {
                    photoMainInfo.frame(maxWidth: .infinity, alignment: .leading)
                    if showsOpenStatus { statusBadge(onPhoto: true) }
                }
            }
        }.foregroundStyle(.white).padding(.horizontal, 16).padding(.vertical, 12)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background { photoCaptionShade }
    }

    private var photoCaptionShade: some View {
        GeometryReader { geometry in
            LinearGradient(stops: [.init(color: .clear, location: 0), .init(color: .black.opacity(0.6), location: 0.25),
                .init(color: .black.opacity(0.88), location: 1)], startPoint: .top, endPoint: .bottom)
                .frame(width: geometry.size.width, height: geometry.size.height + 24).offset(y: -24)
        }.allowsHitTesting(false).accessibilityHidden(true)
    }

    private var photoMainInfo: some View {
        VStack(alignment: .leading, spacing: 6) {
            title
            locationDetails(onPhoto: true)
            if let wave = shop.decoration?.waveLabel {
                Text(wave)
                    .font(CoffeePeekNativeStyle.font(.small)).foregroundStyle(.white.opacity(0.9))
            }
        }
    }

    private var hasDescriptionContent: Bool {
        let note = supportingText?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        return !note.isEmpty || (catalogDetails &&
            (shop.decoration?.brewMethods.isEmpty == false || shop.decoration?.roasterLogos.isEmpty == false))
    }

    private var descriptionContent: some View {
        Button { actions.call(action, shop.id) } label: {
            VStack(alignment: .leading, spacing: 8) {
                if catalogDetails && shop.decoration?.brewMethods.isEmpty == false { brewMethods }
                if catalogDetails && shop.decoration?.roasterLogos.isEmpty == false { roasterLogos }
                if let supportingText, !supportingText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                    Text(supportingText).font(CoffeePeekNativeStyle.font(.body)).fixedSize(horizontal: false, vertical: true)
                        .multilineTextAlignment(.leading).frame(maxWidth: .infinity, alignment: .leading)
                }
            }.padding(16).frame(maxWidth: .infinity, alignment: .leading).contentShape(Rectangle())
        }.buttonStyle(.plain)
    }

    @ViewBuilder private var photoRating: some View {
        if let rating = shop.rating {
            HStack(spacing: 4) {
                Image(systemName: "star.fill").foregroundStyle(CoffeePeekNativeStyle.accent).accessibilityHidden(true)
                Text(rating).foregroundStyle(.white)
                if let decoration = shop.decoration, decoration.ratingCount > 0 {
                    Text("(\(decoration.ratingCount))").foregroundStyle(.white.opacity(0.9))
                }
            }.font(CoffeePeekNativeStyle.font(.small, weight: "SemiBold"))
                .padding(8).background(CoffeePeekNativeStyle.photoBadge, in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusPhoto))
        }
    }

    @ViewBuilder private var photoNewBadge: some View {
        if shop.isNew {
            Label(labels["new"] ?? "", systemImage: "sparkles")
                .font(CoffeePeekNativeStyle.font(.small, weight: "SemiBold")).foregroundStyle(.white)
                .padding(8).background(CoffeePeekNativeStyle.photoBadge, in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusPhoto))
        }
    }

    private var title: some View {
        Text(shop.title).font(CoffeePeekNativeStyle.font(.headline))
            .lineLimit(detailsOnPhoto && dynamicTypeSize.isAccessibilitySize ? 3 : 2)
    }

    private var status: some View { statusBadge(onPhoto: false) }

    @ViewBuilder private func statusBadge(onPhoto: Bool) -> some View {
        if showsOpenStatus {
            HStack(spacing: 4) {
                if onPhoto { Circle().fill(shop.open ? CoffeePeekNativeStyle.success : .white.opacity(0.6)).frame(width: 5, height: 5).accessibilityHidden(true) }
                Text(labels[shop.open ? "open" : "closed"] ?? "")
            }.font(CoffeePeekNativeStyle.font(.small, weight: "SemiBold"))
                .foregroundStyle(onPhoto ? .white : statusForeground)
                .padding(.horizontal, 8).padding(.vertical, 4)
                .background(onPhoto ? CoffeePeekNativeStyle.photoBadge : statusBackground, in: Capsule())
        }
    }

    private var statusForeground: Color {
        shop.open ? CoffeePeekNativeStyle.successText : CoffeePeekNativeStyle.secondary
    }

    private var statusBackground: Color {
        shop.open ? CoffeePeekNativeStyle.success.opacity(0.12) : CoffeePeekNativeStyle.surfaceVariant
    }

    private var brewMethods: some View {
        HStack(spacing: 4) {
            ForEach(Array((shop.decoration?.brewMethods ?? []).prefix(2).enumerated()), id: \.offset) { _, method in
                HStack(spacing: 4) {
                    if let icon = method.icon {
                        Image(uiImage: icon).renderingMode(.template).resizable().scaledToFit()
                            .frame(width: 14, height: 14).accessibilityHidden(true)
                    }
                    Text(method.name).lineLimit(1)
                }.padding(.horizontal, 8).padding(.vertical, 6)
                    .background(CoffeePeekNativeStyle.background, in: Capsule())
            }
            if let methods = shop.decoration?.brewMethods, methods.count > 2 { Text("+\(methods.count - 2)") }
        }.font(CoffeePeekNativeStyle.font(.small)).foregroundStyle(CoffeePeekNativeStyle.secondary)
    }

    private var roasterLogos: some View {
        HStack(spacing: -14) {
            ForEach(Array((shop.decoration?.roasterLogos ?? []).prefix(3).enumerated()), id: \.offset) { _, url in
                CoffeePeekCardImage(url: url, symbol: nil, fits: true, loadImage: actions.image)
                    .frame(width: 36, height: 36).background(CoffeePeekNativeStyle.surface)
                    .clipShape(Circle()).overlay { Circle().stroke(CoffeePeekNativeStyle.border, lineWidth: 1) }
            }
        }
    }

    private var photo: some View {
        CoffeePeekCardImage(url: shop.photoUrl, symbol: nil, loadImage: actions.image)
    }

    private var details: some View { locationDetails(onPhoto: false) }

    @ViewBuilder private func locationDetails(onPhoto: Bool) -> some View {
        let foreground = onPhoto ? Color.white.opacity(0.9) : CoffeePeekNativeStyle.secondary
        if !locationSummary.isEmpty {
            Text(locationSummary).font(CoffeePeekNativeStyle.font(.caption)).foregroundStyle(foreground)
                .lineLimit(dynamicTypeSize.isAccessibilitySize ? 3 : 1)
        }
        if let hours = shop.hours {
            Text(hours).font(CoffeePeekNativeStyle.font(.small)).foregroundStyle(foreground).lineLimit(1)
        }
        if !picker && !compact && catalogDetails && !shop.tags.isEmpty {
            Text(shop.tags.prefix(3).joined(separator: " · "))
                .font(CoffeePeekNativeStyle.font(.small)).foregroundStyle(foreground).lineLimit(2)
        }
    }

    private var locationSummary: String {
        [shop.address, shop.distance].compactMap { $0 }.filter { !$0.isEmpty }.joined(separator: " · ")
    }

    private var favorite: some View {
        Button { actions.call("favorite", shop.id) } label: {
            CoffeePeekLikeIcon(selected: shop.favorite, unselectedColor: .white, isLoading: shop.favoriteBusy)
                .frame(width: 44, height: 44).background(CoffeePeekNativeStyle.photoBadge, in: Circle())
        }
        .buttonStyle(.plain).disabled(shop.favoriteBusy).accessibilityLabel(shop.favoriteLabel)
        .discoveryExposure("favorite", id: "favorite-\(shop.id)-\(compact)")
    }
}

/// The discovery card before its data arrives: the same cover and text rows, so the real card replaces it without a jump.
struct DiscoveryShopCardSkeleton: View {
    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            CoffeePeekNativeStyle.surfaceVariant.aspectRatio(2, contentMode: .fit)
            VStack(alignment: .leading, spacing: 6) {
                Text(verbatim: "CoffeePeek shop").font(CoffeePeekNativeStyle.font(.headline))
                Text(verbatim: "Street name, 10 · 500 m").font(CoffeePeekNativeStyle.font(.caption))
                Text(verbatim: "Coffee shop").font(CoffeePeekNativeStyle.font(.small))
            }.lineLimit(1).foregroundStyle(CoffeePeekNativeStyle.secondary).redacted(reason: .placeholder)
                .padding(.horizontal, 16).padding(.vertical, 12).frame(maxWidth: .infinity, alignment: .leading)
        }
        .background(CoffeePeekNativeStyle.surface)
        .clipShape(RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusCard))
        .overlay { RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusCard).stroke(CoffeePeekNativeStyle.border, lineWidth: 1) }
    }
}

#Preview("Shop card loading light") { DiscoveryShopCardSkeleton().frame(width: 280).padding().preferredColorScheme(.light) }
#Preview("Shop card loading dark") { DiscoveryShopCardSkeleton().frame(width: 280).padding().preferredColorScheme(.dark) }

/// A large caption grows the photo instead of colliding with its rating/favorite controls.
private struct DiscoveryShopPhotoLayout: Layout {
    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let width = proposal.width.flatMap { $0.isFinite ? $0 : nil } ?? 320
        let captionHeight = subviews.first?.sizeThatFits(.init(width: width, height: nil)).height ?? 0
        return CGSize(width: width, height: max(width / 1.7, captionHeight))
    }
    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        subviews.first?.place(at: bounds.origin, anchor: .topLeading, proposal: .init(width: bounds.width, height: bounds.height))
    }
}

@MainActor
private func discoveryMapCardPreview() -> some View {
    VStack(spacing: 8) {
        ForEach([discoveryPreviewState().mapShops[0], discoveryPendingPreviewShop()], id: \.id) { shop in
            DiscoveryShopCard(shop: shop, picker: false, compact: true, labels: discoveryPreviewState().labels,
                actions: DiscoveryNativeActions(), action: "map-open")
        }
    }.padding()
}
#Preview("Map cards light") { discoveryMapCardPreview().preferredColorScheme(.light) }
#Preview("Map cards dark") { discoveryMapCardPreview().preferredColorScheme(.dark) }

#Preview("Discovery shop light") {
    DiscoveryShopCard(shop: discoveryPreviewState().shops[0], picker: false, compact: false,
        labels: discoveryPreviewState().labels, actions: DiscoveryNativeActions()).padding().preferredColorScheme(.light)
}

#Preview("Discovery shop dark") {
    DiscoveryShopCard(shop: discoveryPreviewState().shops[0], picker: false, compact: false,
        labels: discoveryPreviewState().labels, actions: DiscoveryNativeActions()).padding().preferredColorScheme(.dark)
}

#Preview("Check-in shop choice light") {
    DiscoveryShopCard(shop: discoveryPreviewState().shops[0], picker: true, compact: true,
        labels: discoveryPreviewState().labels, actions: DiscoveryNativeActions()).padding().preferredColorScheme(.light)
}

#Preview("Editorial shop note light") {
    DiscoveryShopCard(shop: discoveryPreviewState().shops[0], picker: false, compact: false,
        labels: discoveryPreviewState().labels, actions: DiscoveryNativeActions(),
        supportingText: "Seasonal filter coffee and breakfast all day. The entrance is from the courtyard.", detailsOnPhoto: true)
        .padding().preferredColorScheme(.light)
}

#Preview("Editorial shop note dark large") {
    ScrollView {
        DiscoveryShopCard(shop: discoveryPreviewState().shops[0], picker: false, compact: false,
            labels: discoveryPreviewState().labels, actions: DiscoveryNativeActions(),
            supportingText: "Seasonal filter coffee and breakfast all day. The entrance is from the courtyard.", detailsOnPhoto: true).padding()
    }.frame(width: 320).environment(\.dynamicTypeSize, .accessibility2).preferredColorScheme(.dark)
}

#Preview("Editorial shop note dark") {
    DiscoveryShopCard(shop: discoveryPreviewState().shops[0], picker: false, compact: false,
        labels: discoveryPreviewState().labels, actions: DiscoveryNativeActions(),
        supportingText: "Seasonal filter coffee and breakfast all day. The entrance is from the courtyard.", detailsOnPhoto: true)
        .padding().preferredColorScheme(.dark)
}

#Preview("Editorial shop note light large") {
    ScrollView {
        DiscoveryShopCard(shop: discoveryPreviewState().shops[0], picker: false, compact: false,
            labels: discoveryPreviewState().labels, actions: DiscoveryNativeActions(),
            supportingText: "Seasonal filter coffee and breakfast all day. The entrance is from the courtyard.", detailsOnPhoto: true).padding()
    }.frame(width: 320).environment(\.dynamicTypeSize, .accessibility2).preferredColorScheme(.light)
}

#Preview("Check-in shop choice dark") {
    DiscoveryShopCard(shop: discoveryPreviewState().shops[0], picker: true, compact: true,
        labels: discoveryPreviewState().labels, actions: DiscoveryNativeActions()).padding().preferredColorScheme(.dark)
}

#Preview("Editorial shop without description light") {
    DiscoveryShopCard(shop: discoveryPreviewState().shops[0], picker: false, compact: false,
        labels: discoveryPreviewState().labels, actions: DiscoveryNativeActions(), detailsOnPhoto: true)
        .padding().preferredColorScheme(.light)
}
#Preview("Editorial shop without description dark") {
    DiscoveryShopCard(shop: discoveryPreviewState().shops[0], picker: false, compact: false,
        labels: discoveryPreviewState().labels, actions: DiscoveryNativeActions(), detailsOnPhoto: true)
        .padding().preferredColorScheme(.dark)
}
