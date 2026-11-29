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
    init(source: IosCommunityStory) {
        author = source.author
        avatar = source.avatar
        date = source.date
        title = source.title
        rating = source.rating?.doubleValue
        drink = source.drink
    }
    init(author: String, title: String, rating: Double?, drink: String?) {
        self.author = author; avatar = nil; date = "28 нояб. 2026"
        self.title = title; self.rating = rating; self.drink = drink
    }
}

struct CommunityStoryCanvas: View {
    let data: CommunityStoryCardData
    let note: String
    let photoUrls: [String]
    let images: [String: UIImage]
    let dark: Bool
    let photoBackground: Bool
    let pageLabel: String

    var body: some View {
        ZStack(alignment: photoBackground ? .bottom : .center) {
            CoffeePeekNativeStyle.color(dark ? 0x1A1412 : 0xF8F1DD)
            if photoBackground, let url = photoUrls.first, let photo = images[url] {
                Image(uiImage: photo).resizable().scaledToFill().frame(width: 1080, height: 1920).clipped()
                LinearGradient(colors: [.clear, .black.opacity(0.45)], startPoint: .top, endPoint: .bottom)
            }
            card.padding(.horizontal, 72).padding(.vertical, 160)
        }.frame(width: 1080, height: 1920).clipped()
            .environment(\.colorScheme, dark ? .dark : .light).environment(\.dynamicTypeSize, .medium)
    }

    private var card: some View {
        VStack(alignment: .leading, spacing: 0) {
            author.padding(.bottom, 20)
            Text(data.title).font(Font(CoffeePeekNativeStyle.fixedFont(50, weight: "Bold")))
                .fixedSize(horizontal: false, vertical: true)
            if let rating = data.rating { stars(rating).padding(.top, 10) }
            if !note.isEmpty {
                Text(note).font(Font(CoffeePeekNativeStyle.fixedFont(36)))
                    .fixedSize(horizontal: false, vertical: true).padding(.top, 18)
            }
            if !photoBackground && !photoUrls.isEmpty { photos.padding(.top, 22) }
            if let drink = data.drink, !drink.isEmpty {
                HStack {
                    Spacer(minLength: 0)
                    Label(drink, systemImage: "cup.and.saucer").font(Font(CoffeePeekNativeStyle.fixedFont(32)))
                        .foregroundStyle(CoffeePeekNativeStyle.secondary)
                }.padding(.top, 18)
            }
            footer.padding(.top, 24)
        }.padding(.horizontal, 60).padding(.vertical, 36).frame(maxWidth: .infinity, alignment: .leading)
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
                        Text(String(data.author.prefix(1)).uppercased()).font(Font(CoffeePeekNativeStyle.fixedFont(38, weight: "Bold")))
                            .foregroundStyle(CoffeePeekNativeStyle.color(0x1A1412))
                    }
                }
            }.frame(width: 96, height: 96).clipShape(Circle())
            VStack(alignment: .leading, spacing: 6) {
                Text(data.author).font(Font(CoffeePeekNativeStyle.fixedFont(36, weight: "Bold")))
                Text(data.date).font(Font(CoffeePeekNativeStyle.fixedFont(28))).foregroundStyle(CoffeePeekNativeStyle.secondary)
            }
        }
    }

    private func stars(_ value: Double) -> some View {
        HStack(spacing: 10) {
            ForEach(0..<5) { index in
                Image(systemName: "star.fill").foregroundStyle(CoffeePeekNativeStyle.border)
                    .overlay(alignment: .leading) {
                        Image(systemName: "star.fill").foregroundStyle(CoffeePeekNativeStyle.accent)
                            .mask(alignment: .leading) { Rectangle().frame(width: 48 * min(1, max(0, value - Double(index)))) }
                    }.font(.system(size: 42)).frame(width: 48, height: 48)
            }
            Text(String(format: "%.1f", value)).font(Font(CoffeePeekNativeStyle.fixedFont(36))).padding(.leading, 12)
        }
    }

    private var photos: some View {
        HStack(spacing: 24) {
            ForEach(Array(photoUrls.enumerated()), id: \.offset) { _, url in
                Group {
                    if let image = images[url] { Image(uiImage: image).resizable().scaledToFill() }
                    else { CoffeePeekNativeStyle.surfaceVariant }
                }.frame(width: photoUrls.count == 1 ? 816 : 396, height: 560).clipped()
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

#Preview("Story light") {
    CommunityStoryCanvas(data: .init(author: "Матвей", title: "LoveCoffee", rating: 4.7, drink: "V60 / воронка"),
        note: "Яркая воронка с нотами ягод", photoUrls: [], images: [:], dark: false, photoBackground: false, pageLabel: "")
        .scaleEffect(0.3, anchor: .topLeading).frame(width: 324, height: 576)
}
#Preview("Story dark") {
    CommunityStoryCanvas(data: .init(author: "CoffeePeek", title: "River", rating: 5, drink: "V60 / воронка"),
        note: "", photoUrls: [], images: [:], dark: true, photoBackground: false, pageLabel: "")
        .scaleEffect(0.3, anchor: .topLeading).frame(width: 324, height: 576)
}
