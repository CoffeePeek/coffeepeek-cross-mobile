import SwiftUI

struct CollectionEditorContent<Cover: View>: View {
    let title: String
    let description: String
    let isPublic: Bool
    let enabled: Bool
    let strings: CollectionsWorkspaceStrings
    let onTitle: (String) -> Void
    let onDescription: (String) -> Void
    let onVisibility: (Bool) -> Void
    @ViewBuilder let cover: () -> Cover

    var body: some View {
        VStack(alignment: .leading, spacing: 20) {
            HStack(alignment: .top, spacing: 16) {
                cover()
                TextField(strings["collections_name"], text: Binding(get: { title }, set: { onTitle($0) }))
                    .textFieldStyle(.roundedBorder).disabled(!enabled)
            }
            Text(strings["collections_description"]).font(CoffeePeekNativeStyle.font(.caption)).foregroundStyle(CoffeePeekNativeStyle.secondary)
            TextField(strings["collections_description_placeholder"],
                text: Binding(get: { description }, set: { onDescription($0) }), axis: .vertical)
                .lineLimit(3...6).textFieldStyle(.roundedBorder).disabled(!enabled)
            Toggle(strings["collections_public_switch"], isOn: Binding(get: { isPublic }, set: { onVisibility($0) }))
                .tint(CoffeePeekNativeStyle.accent).disabled(!enabled)
            Text(strings[isPublic ? "collections_public_hint" : "collections_private_hint"])
                .font(CoffeePeekNativeStyle.font(.caption)).foregroundStyle(CoffeePeekNativeStyle.secondary)
        }
    }
}

let coffeePeekCollectionPhotoRatio: CGFloat = 3.0 / 2.0

/// The same cover/caption treatment for personal and editorial collections, including their hero.
struct CoffeePeekCollectionCard<Cover: View>: View {
    let title: String
    let subtitle: String
    var aspectRatio: CGFloat? = nil
    var prominent = false
    var bottomCornersOnly = false
    @ViewBuilder let cover: () -> Cover
    @ScaledMetric(relativeTo: .body) private var minimumHeight: CGFloat = 128
    @ScaledMetric(relativeTo: .body) private var heroMinimumHeight: CGFloat = 280

    var body: some View {
        Color.clear.aspectRatio(aspectRatio ?? coffeePeekCollectionPhotoRatio, contentMode: .fit)
            .frame(minHeight: aspectRatio == nil ? nil : (prominent ? heroMinimumHeight : minimumHeight))
            .overlay {
                GeometryReader { geometry in
                    ZStack(alignment: .bottomLeading) {
                        cover().frame(width: geometry.size.width, height: geometry.size.height).clipped().accessibilityHidden(true)
                        LinearGradient(stops: [.init(color: .black.opacity(0.16), location: 0),
                            .init(color: .clear, location: 0.3), .init(color: .black.opacity(0.88), location: 1)],
                            startPoint: .top, endPoint: .bottom).allowsHitTesting(false)
                        caption
                    }
                }
            }
            .clipShape(UnevenRoundedRectangle(topLeadingRadius: bottomCornersOnly ? 0 : 16,
                bottomLeadingRadius: prominent ? 24 : 16, bottomTrailingRadius: prominent ? 24 : 16,
                topTrailingRadius: bottomCornersOnly ? 0 : 16))
            .accessibilityElement(children: .combine)
    }

    private var caption: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(title).font(CoffeePeekNativeStyle.font(prominent ? .title2 : .headline))
                .lineLimit(prominent ? 3 : 2).accessibilityAddTraits(prominent ? .isHeader : [])
            Text(subtitle).font(CoffeePeekNativeStyle.font(prominent ? .body : .caption)).lineLimit(2).foregroundStyle(.white.opacity(0.9))
        }.foregroundStyle(.white).padding(prominent ? 20 : 12).frame(maxWidth: .infinity, alignment: .leading)
    }
}

@MainActor
private func collectionContentSample() -> some View {
    ScrollView {
        VStack(alignment: .leading, spacing: 24) {
            CollectionEditorContent(title: "Coffee weekend", description: "Favorite places", isPublic: true,
                enabled: true, strings: CollectionsWorkspaceStrings(languageTag: "en"),
                onTitle: { _ in }, onDescription: { _ in }, onVisibility: { _ in }) {
                    CoffeePeekPhotoPlaceholder().frame(width: 108, height: 108).clipShape(RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusBlock))
                }
            LazyVStack(spacing: 16) {
                ForEach(0..<5) { index in
                    CoffeePeekCollectionCard(title: index == 0 ? "Coffee weekend with friends" : "Collection \(index + 1)",
                        subtitle: CollectionsWorkspaceStrings(languageTag: "en").count(7)) { CoffeePeekPhotoPlaceholder() }
                }
            }
        }.padding(16)
    }.font(CoffeePeekNativeStyle.font(.body)).foregroundStyle(CoffeePeekNativeStyle.foreground)
        .background(CoffeePeekNativeStyle.background)
}

#Preview("Collection workspace light") {
    collectionContentSample().preferredColorScheme(.light)
}
#Preview("Collection workspace dark") {
    collectionContentSample().preferredColorScheme(.dark).environment(\.dynamicTypeSize, .accessibility2)
}

