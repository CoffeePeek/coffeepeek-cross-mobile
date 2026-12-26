import SwiftUI

/// The owner reads a collection here; changing it is a separate, explicit step.
struct CollectionDetailContent<Cover: View, Places: View>: View {
    let title: String
    let description: String
    let isPublic: Bool
    let count: Int32
    let strings: CollectionsWorkspaceStrings
    @ViewBuilder let cover: () -> Cover
    @ViewBuilder let places: () -> Places

    var body: some View {
        VStack(alignment: .leading, spacing: 20) {
            Color.clear.aspectRatio(coffeePeekCollectionPhotoRatio, contentMode: .fit)
                .overlay { cover() }.clipShape(RoundedRectangle(cornerRadius: 20))
            summary
            if count > 0 { LazyVStack(alignment: .leading, spacing: 12, content: places) } else { empty }
        }
    }

    private var summary: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(title).font(CoffeePeekNativeStyle.font(28, weight: "Bold", relativeTo: .title))
                .accessibilityAddTraits(.isHeader)
            HStack(spacing: 6) {
                Image(systemName: isPublic ? "globe" : "lock").accessibilityHidden(true)
                Text(strings[isPublic ? "collections_public_label" : "collections_private_label"] + " · " + strings.count(count))
            }
            .font(CoffeePeekNativeStyle.font(14, relativeTo: .subheadline)).foregroundStyle(CoffeePeekNativeStyle.secondary)
            if !description.isEmpty { Text(description).padding(.top, 6) }
        }
        .fixedSize(horizontal: false, vertical: true)
    }

    private var empty: some View {
        VStack(spacing: 8) {
            Image(systemName: "heart").font(.largeTitle).foregroundStyle(CoffeePeekNativeStyle.secondary).accessibilityHidden(true)
            Text(strings["collections_saved_empty"]).font(CoffeePeekNativeStyle.font(17, weight: "Semibold", relativeTo: .headline))
            Text(strings["collections_add_places_hint"]).foregroundStyle(CoffeePeekNativeStyle.secondary)
        }
        .multilineTextAlignment(.center).frame(maxWidth: .infinity).padding(.vertical, 24)
    }
}

@MainActor
private func collectionDetailSample(count: Int32) -> some View {
    ScrollView {
        CollectionDetailContent(title: "Coffee weekend", description: "For a slow morning", isPublic: count > 0,
            count: count, strings: CollectionsWorkspaceStrings(languageTag: "en")) { CoffeePeekPhotoPlaceholder() } places: {
                ForEach(0..<Int(count), id: \.self) { index in Text("Coffee shop \(index + 1)").frame(minHeight: 60) }
            }.padding(16)
    }.font(CoffeePeekNativeStyle.font(16)).foregroundStyle(CoffeePeekNativeStyle.foreground)
        .background(CoffeePeekNativeStyle.background)
}

#Preview("Collection detail light") { collectionDetailSample(count: 3).preferredColorScheme(.light) }
#Preview("Collection detail dark") {
    collectionDetailSample(count: 3).preferredColorScheme(.dark).environment(\.dynamicTypeSize, .accessibility2)
}
#Preview("Empty collection light") { collectionDetailSample(count: 0).preferredColorScheme(.light) }
#Preview("Empty collection dark") { collectionDetailSample(count: 0).preferredColorScheme(.dark) }
