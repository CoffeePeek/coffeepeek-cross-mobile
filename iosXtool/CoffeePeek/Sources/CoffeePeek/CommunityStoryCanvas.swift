import ComposeApp
import SwiftUI
import UIKit

struct CommunityStoryCardData {
    var author: String
    var avatar: String?
    var date: String
    var title: String
    var rating: Double?
    var drink: String?
    var authorRating: String
    init(source: IosCommunityStory) {
        author = source.author
        avatar = source.avatar
        date = source.date
        title = source.title
        rating = source.rating?.doubleValue
        drink = source.drink
        authorRating = source.label(key: "authorRating")
    }
    init(author: String, title: String, rating: Double?, drink: String?, authorRating: String = "Оценка автора") {
        self.author = author; avatar = nil; date = "28 нояб. 2026"
        self.title = title; self.rating = rating; self.drink = drink
        self.authorRating = authorRating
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
    let pageLabel: String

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
            Text(data.title).font(Font(CoffeePeekNativeStyle.fixedFont(76, weight: "Bold")))
                .fixedSize(horizontal: false, vertical: true)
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
                Text(data.date).font(Font(CoffeePeekNativeStyle.fixedFont(36))).foregroundStyle(CoffeePeekNativeStyle.secondary)
            }
        }
    }

    private var photos: some View {
        HStack(spacing: 24) {
            ForEach(Array(photoUrls.enumerated()), id: \.offset) { _, url in
                Group {
                    if let image = images[url] { Image(uiImage: image).resizable().scaledToFill() }
                    else { CoffeePeekNativeStyle.surfaceVariant }
                }.frame(width: photoUrls.count == 1 ? 864 : 420, height: 544).clipped()
                    .clipShape(RoundedRectangle(cornerRadius: 28))
            }
        }
    }

    private var footer: some View {
        VStack(spacing: 18) {
            Rectangle().fill(CoffeePeekNativeStyle.border).frame(height: 1.5)
            HStack {
                Text(pageLabel).font(Font(CoffeePeekNativeStyle.fixedFont(26))).foregroundStyle(CoffeePeekNativeStyle.secondary)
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
                Text(drink).font(Font(CoffeePeekNativeStyle.fixedFont(36))).fixedSize(horizontal: false, vertical: true)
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
    CommunityStoryCanvas(data: .init(author: "Матвей", title: "LoveCoffee", rating: 4.7, drink: "V60 / воронка"),
        note: "Яркая воронка с нотами ягод", photoUrls: [], images: [:], dark: false, pageLabel: "")
        .scaleEffect(0.3, anchor: .topLeading).frame(width: 324, height: 576)
}
#Preview("Story dark") {
    CommunityStoryCanvas(data: .init(author: "CoffeePeek", title: "River", rating: 5, drink: "V60 / воронка"),
        note: "", photoUrls: [], images: [:], dark: true, pageLabel: "")
        .scaleEffect(0.3, anchor: .topLeading).frame(width: 324, height: 576)
}
