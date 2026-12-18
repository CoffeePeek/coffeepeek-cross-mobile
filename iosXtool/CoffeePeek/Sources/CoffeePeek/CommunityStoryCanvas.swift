import ComposeApp
import SwiftUI
import UIKit
import CoreText

struct CommunityStoryCardData {
    var author: String
    var avatar: String?
    var date: String
    var title: String
    var bagUrl: String?
    var roaster: String?
    var rating: Double?
    var drink: String?
    var authorRating: String
    init(source: IosCommunityStory) {
        author = source.author
        avatar = source.avatar
        date = source.date
        title = source.title
        bagUrl = source.bagUrl
        roaster = source.roaster
        rating = source.rating?.doubleValue
        drink = source.drink
        authorRating = source.label(key: "authorRating")
    }
    init(author: String, title: String, rating: Double?, drink: String?, authorRating: String = "Author’s rating",
         bagUrl: String? = nil, roaster: String? = nil) {
        self.author = author; avatar = nil; date = "Nov 28, 2026"
        self.title = title; self.rating = rating; self.drink = drink
        self.authorRating = authorRating
        self.bagUrl = bagUrl; self.roaster = roaster
    }

    @MainActor var availableHeight: Double {
        let name = textBounds(author, size: 44, width: 692, bold: true, lines: 2).height
        let dateHeight = textBounds(date, size: 36, width: 692, lines: 1).height
        let authorHeight = max(136, name + dateHeight + 8)
        let titleHeight = headingHeight
        let metadata = metadataHeight
        return Double(max(0, 1600 - 44 - authorHeight - 28 - titleHeight - (metadata > 0 ? metadata + 16 : 0) - 156))
    }

    @MainActor private var headingHeight: CGFloat {
        guard bagUrl != nil else { return textBounds(title, size: 76, bold: true, lines: 3).height }
        let name = textBounds(title, size: 52, width: 692, bold: true, lines: 2).height
        let origin = roaster.map { textBounds($0, size: 36, width: 692, lines: 1).height + 8 } ?? 0
        return max(168, name + origin)
    }

    @MainActor private var metadataHeight: CGFloat {
        let label = textBounds(authorRating, size: 35)
        let value = rating.map { textBounds(String(format: "%.1f", $0), size: 42, bold: true) }
        let ratingWidth = value.map { label.width + 16 + 56 + $0.width } ?? 0
        let ratingHeight = value.map { max(60, max(label.height, $0.height)) } ?? 0
        let brew = drink.flatMap { $0.isEmpty ? nil : textBounds($0, size: 36, width: 792, lines: 2) }
        let brewHeight = brew.map { max(52, $0.height) } ?? 0
        if let brew, value != nil, ratingWidth + 120 + brew.width <= 848 { return max(ratingHeight, brewHeight) }
        return ratingHeight + brewHeight + (value != nil && brew != nil ? 12 : 0)
    }

    @MainActor private func textBounds(_ text: String, size: CGFloat, width: CGFloat = 848,
                                      bold: Bool = false, lines: CGFloat = .greatestFiniteMagnitude) -> CGSize {
        let font = CoffeePeekNativeStyle.fixedFont(size, weight: bold ? "Bold" : "Regular")
        let bounds = (text as NSString).boundingRect(with: CGSize(width: width, height: .greatestFiniteMagnitude),
            options: [.usesLineFragmentOrigin, .usesFontLeading], attributes: [.font: font], context: nil)
        let lineHeight = CTFontGetAscent(font) + CTFontGetDescent(font) + CTFontGetLeading(font)
        return CGSize(width: ceil(bounds.width), height: min(ceil(bounds.height), ceil(lineHeight * lines)))
    }
}

struct CommunityStoryCanvas: View {
    let data: CommunityStoryCardData
    let note: String
    let photoUrls: [String]
    let images: [String: UIImage]
    let dark: Bool
    var patterned: Bool = false
    var brewImages: [UIImage] = []
    var photoHeight: CGFloat = 544

    var body: some View {
        ZStack {
            CoffeePeekNativeStyle.color(dark ? 0x1A1412 : 0xF8F1DD)
            if patterned { CommunityStoryBrewPattern(images: brewImages, dark: dark) }
            card.padding(.horizontal, 72).padding(.vertical, 160)
        }.frame(width: 1080, height: 1920).clipped()
            .environment(\.colorScheme, dark ? .dark : .light).environment(\.dynamicTypeSize, .medium)
    }

    private var card: some View {
        VStack(alignment: .leading, spacing: 0) {
            author.padding(.bottom, 28)
            heading
            if data.rating != nil || !(data.drink ?? "").isEmpty {
                CommunityStoryMetadata(data: data).padding(.top, 16)
            }
            if !photoUrls.isEmpty { photos.padding(.horizontal, -8).padding(.top, 24) }
            if !note.isEmpty {
                Text(note).font(Font(CoffeePeekNativeStyle.fixedFont(40)))
                    .fixedSize(horizontal: false, vertical: true).padding(.top, 28)
            }
            footer.padding(.top, 32)
        }.padding(.horizontal, 44).padding(.vertical, 44).frame(maxWidth: .infinity, alignment: .leading)
            .foregroundStyle(CoffeePeekNativeStyle.foreground)
            .background(CoffeePeekNativeStyle.surface, in: RoundedRectangle(cornerRadius: 48))
            .overlay { RoundedRectangle(cornerRadius: 48).strokeBorder(CoffeePeekNativeStyle.border, lineWidth: 1.5) }
            .shadow(color: .black.opacity(dark ? 0.12 : 0.10), radius: 24, y: 16)
    }

    @ViewBuilder private var heading: some View {
        if let url = data.bagUrl {
            HStack(spacing: 20) {
                Group {
                    if let image = images[url] { Image(uiImage: image).resizable().scaledToFit() }
                    else { Color.clear }
                }.frame(width: 136, height: 168).clipShape(RoundedRectangle(cornerRadius: 12))
                VStack(alignment: .leading, spacing: 8) {
                    Text(data.title).font(Font(CoffeePeekNativeStyle.fixedFont(52, weight: "Bold")))
                        .lineLimit(2).truncationMode(.tail).fixedSize(horizontal: false, vertical: true)
                    if let roaster = data.roaster {
                        Text(roaster).font(Font(CoffeePeekNativeStyle.fixedFont(36)))
                            .foregroundStyle(CoffeePeekNativeStyle.secondary).lineLimit(1)
                    }
                }.frame(maxWidth: .infinity, alignment: .leading)
            }
        } else {
            Text(data.title).font(Font(CoffeePeekNativeStyle.fixedFont(76, weight: "Bold")))
                .lineLimit(3).truncationMode(.tail).fixedSize(horizontal: false, vertical: true)
        }
    }

    private var author: some View {
        HStack(spacing: 20) {
            Group {
                if let url = data.avatar, let image = images[url] { Image(uiImage: image).resizable().scaledToFill() }
                else {
                    CoffeePeekNativeStyle.color(0xF8F1DD).overlay {
                        Text(String(data.author.prefix(1)).uppercased()).font(Font(CoffeePeekNativeStyle.fixedFont(54, weight: "Bold")))
                            .foregroundStyle(CoffeePeekNativeStyle.color(0x1A1412))
                    }
                }
            }.frame(width: 136, height: 136).clipShape(Circle())
            VStack(alignment: .leading, spacing: 8) {
                Text(data.author).font(Font(CoffeePeekNativeStyle.fixedFont(44, weight: "Bold")))
                    .lineLimit(2).truncationMode(.tail)
                Text(data.date).font(Font(CoffeePeekNativeStyle.fixedFont(36))).foregroundStyle(CoffeePeekNativeStyle.secondary)
                    .lineLimit(1)
            }
        }
    }

    private var photos: some View {
        HStack(spacing: 24) {
            ForEach(Array(photoUrls.enumerated()), id: \.offset) { _, url in
                Group {
                    if let image = images[url] { Image(uiImage: image).resizable().scaledToFill() }
                    else { CoffeePeekNativeStyle.surfaceVariant }
                }.frame(width: photoUrls.count == 1 ? 864 : 420, height: photoHeight).clipped()
                    .clipShape(RoundedRectangle(cornerRadius: 28))
            }
        }
    }

    private var footer: some View {
        VStack(spacing: 18) {
            Rectangle().fill(CoffeePeekNativeStyle.border).frame(height: 1.5)
            HStack {
                Spacer()
                HStack(spacing: 0) {
                    Text("Coffee")
                    Text("Peek").foregroundStyle(CoffeePeekNativeStyle.accent)
                }.font(Font(CoffeePeekNativeStyle.fixedFont(44, weight: "Bold")))
            }
        }
    }
}

private struct CommunityStoryMetadata: View {
    let data: CommunityStoryCardData
    private var drink: String? { data.drink.flatMap { $0.isEmpty ? nil : $0 } }

    var body: some View {
        ViewThatFits(in: .horizontal) {
            HStack(spacing: 32) {
                rating
                if data.rating != nil && drink != nil {
                    Rectangle().fill(CoffeePeekNativeStyle.border).frame(width: 1.5, height: 52)
                }
                brew.fixedSize(horizontal: true, vertical: true)
            }.fixedSize(horizontal: true, vertical: true)
            VStack(alignment: .leading, spacing: 12) { rating; brew }
        }.frame(maxWidth: .infinity, alignment: .leading)
    }

    @ViewBuilder private var rating: some View {
        if let value = data.rating {
            HStack(spacing: 16) {
                Text(data.authorRating).font(Font(CoffeePeekNativeStyle.fixedFont(35)))
                    .foregroundStyle(CoffeePeekNativeStyle.secondary)
                Image(systemName: "star.fill").font(.system(size: 42)).frame(width: 44, height: 44)
                    .foregroundStyle(CoffeePeekNativeStyle.accent)
                Text(String(format: "%.1f", value)).font(Font(CoffeePeekNativeStyle.fixedFont(42, weight: "Bold")))
            }.fixedSize(horizontal: true, vertical: true)
        }
    }

    @ViewBuilder private var brew: some View {
        if let drink {
            HStack(alignment: .top, spacing: 12) {
                Image(systemName: "cup.and.saucer").font(.system(size: 40)).frame(width: 44, height: 44)
                Text(drink).font(Font(CoffeePeekNativeStyle.fixedFont(36)))
                    .lineLimit(2).truncationMode(.tail).fixedSize(horizontal: false, vertical: true)
            }.foregroundStyle(CoffeePeekNativeStyle.secondary)
        }
    }
}

private struct CommunityStoryBrewPattern: View {
    let images: [UIImage]
    let dark: Bool
    private let marks: [(CGFloat, CGFloat, Double)] = [(110, 140, -16), (380, 228, 6), (650, 128, 12),
        (962, 226, -18), (732, 332, -16), (132, 1724, 18), (374, 1812, -15), (664, 1716, 7), (964, 1798, -12)]

    var body: some View {
        Canvas { context, _ in
            guard !images.isEmpty else { return }
            for (index, mark) in marks.enumerated() {
                var icon = context.resolve(Image(uiImage: images[index % images.count]).renderingMode(.template))
                icon.shading = .color(CoffeePeekNativeStyle.secondary)
                var tile = context
                tile.opacity = dark ? 0.14 : 0.10
                tile.translateBy(x: mark.0, y: mark.1)
                tile.rotate(by: .degrees(mark.2))
                tile.draw(icon, in: CGRect(x: -56, y: -56, width: 112, height: 112))
            }
        }.accessibilityHidden(true)
    }
}

#Preview("Story light") {
    CommunityStoryCanvas(data: .init(author: "Matvey", title: "LoveCoffee", rating: 4.7, drink: "V60 / pour-over"),
        note: "A bright pour-over with berry notes", photoUrls: [], images: [:], dark: false)
        .scaleEffect(0.3, anchor: .topLeading).frame(width: 324, height: 576)
}
#Preview("Story dark") {
    CommunityStoryCanvas(data: .init(author: "CoffeePeek", title: "River", rating: 5, drink: "V60 / pour-over"),
        note: "", photoUrls: [], images: [:], dark: true)
        .scaleEffect(0.3, anchor: .topLeading).frame(width: 324, height: 576)
}

#Preview("Home story light") {
    CommunityStoryCanvas(data: .init(author: "Matvey", title: "Ethiopia Yirgacheffe", rating: nil, drink: "V60 / pour-over",
        bagUrl: "preview-bag", roaster: "Sibaristica"), note: "A bright pour-over with berry notes", photoUrls: [],
        images: UIImage(systemName: "bag.fill").map { ["preview-bag": $0] } ?? [:], dark: false)
        .scaleEffect(0.3, anchor: .topLeading).frame(width: 324, height: 576)
}
#Preview("Home story dark") {
    CommunityStoryCanvas(data: .init(author: "Matvey", title: "Ethiopia Yirgacheffe", rating: nil, drink: "V60 / pour-over",
        bagUrl: "preview-bag", roaster: "Sibaristica"), note: "A bright pour-over with berry notes", photoUrls: [],
        images: UIImage(systemName: "bag.fill").map { ["preview-bag": $0] } ?? [:], dark: true)
        .scaleEffect(0.3, anchor: .topLeading).frame(width: 324, height: 576)
}
