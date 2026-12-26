import SwiftUI
import CoreText
import UIKit

// SwiftUI access to CoffeePeekTokens, the values shared with Android and the site.
// Screens use these roles, not raw sizes and colors; no UIKit grouped-list defaults.
@MainActor
enum CoffeePeekNativeStyle {
    static let nativeBackground = adaptiveUIColor(CoffeePeekTokens.Colors.background.light, CoffeePeekTokens.Colors.background.dark)
    static let background = Color(uiColor: nativeBackground)
    static let surface = adaptive(CoffeePeekTokens.Colors.surface)
    static let surfaceVariant = adaptive(0xF3F4F6, 0x3D2F28)
    static let foreground = adaptive(CoffeePeekTokens.Colors.text)
    static let secondary = adaptive(CoffeePeekTokens.Colors.textSecondary)
    static let border = adaptive(CoffeePeekTokens.Colors.border)
    /// Fills, stars and selected controls. Text on a light surface uses `secondaryAccent`.
    static let accent = adaptive(CoffeePeekTokens.Colors.accent)
    static let accentPressed = adaptive(CoffeePeekTokens.Colors.accentPressed)
    static let secondaryAccent = adaptive(CoffeePeekTokens.Colors.accentText)
    static let onAccent = adaptive(CoffeePeekTokens.Colors.onAccent)
    static let success = adaptive(CoffeePeekTokens.Colors.success)
    static let successText = adaptive(CoffeePeekTokens.Colors.successText)
    static let error = adaptive(CoffeePeekTokens.Colors.error)
    static let danger = adaptive(CoffeePeekTokens.Colors.danger)
    static let onDanger = adaptive(CoffeePeekTokens.Colors.onDanger)
    /// Badges over photos.
    static let photoBadge = Color.black.opacity(Double(CoffeePeekTokens.Colors.photoBadge.light >> 24) / 255)

    /// Text roles from the shared scale; the only way screens choose a text size.
    enum TextRole {
        case title1, title2, title3, headline, body, callout, caption, small
    }

    // Root-tab titles match design-system headlineMedium; pushed navigation stays compact.
    static var rootHeadingFont: Font { font(.title2) }

    // The bundled static weights share one PostScript name. Loading the actual
    // font data avoids global registration collisions and preserves each weight.
    private static let graphicsFonts: [String: CGFont] = {
        Dictionary(uniqueKeysWithValues: ["regular", "medium", "semibold", "bold"].compactMap { weight in
            loadGraphicsFont(weight).map { (weight, $0) }
        })
    }()

    static func font(_ role: TextRole, weight: String? = nil) -> Font {
        let (token, style) = token(role)
        return font(size: token.size, weight: weight ?? weightName(token.weight), relativeTo: style)
    }

    private static func token(_ role: TextRole) -> (CoffeePeekTokens.TextToken, Font.TextStyle) {
        switch role {
        case .title1: (CoffeePeekTokens.Text.title1, .largeTitle)
        case .title2: (CoffeePeekTokens.Text.title2, .title)
        case .title3: (CoffeePeekTokens.Text.title3, .title2)
        case .headline: (CoffeePeekTokens.Text.headline, .headline)
        case .body: (CoffeePeekTokens.Text.body, .body)
        case .callout: (CoffeePeekTokens.Text.callout, .subheadline)
        case .caption: (CoffeePeekTokens.Text.caption, .footnote)
        case .small: (CoffeePeekTokens.Text.small, .caption)
        }
    }

    private static func weightName(_ weight: Int) -> String {
        switch weight {
        case 700...: "Bold"
        case 600: "SemiBold"
        case 500: "Medium"
        default: "Regular"
        }
    }

    /// Only for text whose size follows its container, such as initials in an avatar.
    static func font(size: CGFloat, weight: String = "Regular", relativeTo: Font.TextStyle = .body) -> Font {
        let scaledSize = UIFontMetrics(forTextStyle: textStyle(relativeTo)).scaledValue(for: size)
        guard let graphicsFont = graphicsFonts[weight.lowercased()] else {
            return .system(size: scaledSize, weight: fallbackWeight(weight))
        }
        return Font(CTFontCreateWithGraphicsFont(graphicsFont, scaledSize, nil, nil))
    }

    /// Export layouts use physical pixels and must not inherit the device's accessibility scale.
    static func fixedFont(_ size: CGFloat, weight: String = "Regular") -> CTFont {
        if let font = graphicsFonts[weight.lowercased()] { return CTFontCreateWithGraphicsFont(font, size, nil, nil) }
        return CTFontCreateWithName(UIFont.systemFont(ofSize: size, weight: uiFallbackWeight(weight)).fontName as CFString, size, nil)
    }

    private static func loadGraphicsFont(_ weight: String) -> CGFont? {
        let resource = "com.coffeepeek.core.designsystem.resources/font"
        for directory in ["compose-resources/composeResources/\(resource)", "compose-resources/\(resource)"] {
            if let url = Bundle.main.url(forResource: "manrope_\(weight)", withExtension: "ttf", subdirectory: directory),
               let provider = CGDataProvider(url: url as CFURL), let font = CGFont(provider) {
                return font
            }
        }
        return nil
    }

    private static func textStyle(_ style: Font.TextStyle) -> UIFont.TextStyle {
        switch style {
        case .largeTitle: .largeTitle
        case .title: .title1
        case .title2: .title2
        case .title3: .title3
        case .headline: .headline
        case .subheadline: .subheadline
        case .callout: .callout
        case .footnote: .footnote
        case .caption: .caption1
        case .caption2: .caption2
        default: .body
        }
    }

    private static func fallbackWeight(_ weight: String) -> Font.Weight {
        switch weight.lowercased() {
        case "bold": .bold
        case "semibold": .semibold
        case "medium": .medium
        default: .regular
        }
    }

    private static func uiFallbackWeight(_ weight: String) -> UIFont.Weight {
        switch weight.lowercased() {
        case "bold": .bold
        case "semibold": .semibold
        case "medium": .medium
        default: .regular
        }
    }

    static func color(_ hex: UInt32) -> Color {
        Color(red: Double((hex >> 16) & 255) / 255, green: Double((hex >> 8) & 255) / 255, blue: Double(hex & 255) / 255)
    }

    static func adaptive(_ light: UInt32, _ dark: UInt32) -> Color {
        Color(uiColor: adaptiveUIColor(light, dark))
    }

    private static func adaptive(_ pair: CoffeePeekTokens.ColorPair) -> Color { adaptive(pair.light, pair.dark) }

    private nonisolated static func adaptiveUIColor(_ light: UInt32, _ dark: UInt32) -> UIColor {
        // SwiftUI can resolve dynamic colors on its background render thread.
        UIColor { @Sendable traits in
            let hex = traits.userInterfaceStyle == .dark ? dark : light
            return UIColor(red: CGFloat((hex >> 16) & 255) / 255, green: CGFloat((hex >> 8) & 255) / 255,
                           blue: CGFloat(hex & 255) / 255, alpha: 1)
        }
    }

}

struct CoffeePeekNativeRootHeader<Trailing: View>: View {
    let title: String
    @ViewBuilder let trailing: Trailing

    var body: some View {
        HStack(spacing: 12) {
            Text(title).font(CoffeePeekNativeStyle.rootHeadingFont)
                .fixedSize(horizontal: false, vertical: true)
                .frame(maxWidth: .infinity, alignment: .leading)
                .accessibilityAddTraits(.isHeader)
            trailing
        }
        .frame(minHeight: 48)
        .padding(.vertical, 12)
        .foregroundStyle(CoffeePeekNativeStyle.foreground)
    }
}

struct CoffeePeekNativeNavigationHeader: View {
    let title: String
    let backLabel: String
    let back: (() -> Void)?
    var trailing: AnyView? = nil

    var body: some View {
        HStack(spacing: 8) {
            if let back {
                Button(action: back) {
                    Image(systemName: "chevron.backward").font(.system(size: 22))
                        .frame(width: 44, height: 44).contentShape(Rectangle())
                }.buttonStyle(.plain).shopDetailGlassCircle().accessibilityLabel(backLabel)
            } else { Color.clear.frame(width: 44, height: 44).accessibilityHidden(true) }
            Text(title).font(CoffeePeekNativeStyle.font(.title3))
                .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                .frame(maxWidth: .infinity).accessibilityAddTraits(.isHeader)
            if let trailing { trailing }
            else { Color.clear.frame(width: 44, height: 44).accessibilityHidden(true) }
        }.padding(.horizontal, 12).padding(.vertical, 8)
            .foregroundStyle(CoffeePeekNativeStyle.foreground).background(CoffeePeekNativeStyle.background)
    }
}

/// A section-header link to the corresponding full list.
struct CoffeePeekNativeSeeAllButton: View {
    let title: String
    var accessibilityTitle: String? = nil
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 4) {
                Text(title)
                Image(systemName: "chevron.forward")
                    .font(.system(size: 12, weight: .semibold))
                    .accessibilityHidden(true)
            }
            .frame(minWidth: 44, minHeight: 44, alignment: .trailing)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .foregroundStyle(CoffeePeekNativeStyle.secondaryAccent)
        .accessibilityLabel(accessibilityTitle ?? title)
    }
}

struct CoffeePeekNativeChevronButton: View {
    let label: String
    var symbol = "chevron.right"
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: symbol).font(.system(size: 20))
                .foregroundStyle(CoffeePeekNativeStyle.foreground)
                .frame(width: 44, height: 44).contentShape(Circle())
        }.buttonStyle(.plain).shopDetailGlassCircle().accessibilityLabel(label)
    }
}

struct CoffeePeekNativeContactIcon: View {
    let kind: String

    var body: some View {
        Group {
            if kind == "instagram" {
                ZStack {
                    RoundedRectangle(cornerRadius: 6).stroke(lineWidth: 2).padding(3)
                    Circle().stroke(lineWidth: 2).padding(8)
                    Circle().frame(width: 3, height: 3).offset(x: 6, y: -6)
                }
            } else {
                Image(systemName: symbol).resizable().scaledToFit().padding(2)
            }
        }.frame(width: 28, height: 28).accessibilityHidden(true)
    }

    private var symbol: String {
        switch kind {
        case "phone": "phone"
        case "email": "envelope"
        default: "globe"
        }
    }
}

struct CoffeePeekNativeContactButton: View {
    let title: String
    let kind: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 10) {
                CoffeePeekNativeContactIcon(kind: kind)
                Text(title).fixedSize(horizontal: false, vertical: true)
            }.padding(.horizontal, 16).frame(minHeight: 48).contentShape(Capsule())
        }.buttonStyle(.plain).foregroundStyle(CoffeePeekNativeStyle.foreground)
            .font(CoffeePeekNativeStyle.font(.headline))
            .overlay { Capsule().strokeBorder(CoffeePeekNativeStyle.border).allowsHitTesting(false) }
    }
}

@MainActor
private func nativeContactControlsPreview() -> some View {
    VStack(spacing: 16) {
        CoffeePeekNativeContactButton(title: "@coffeepeek", kind: "instagram", action: {})
        CoffeePeekNativeContactButton(title: "+375 00 000-00-00", kind: "phone", action: {})
        CoffeePeekNativeChevronButton(label: "All check-ins", action: {})
    }.padding().background(CoffeePeekNativeStyle.background)
}
#Preview("Contacts and disclosure light") { nativeContactControlsPreview().preferredColorScheme(.light) }
#Preview("Contacts and disclosure dark") { nativeContactControlsPreview().preferredColorScheme(.dark) }

#Preview("Native navigation light") {
    CoffeePeekNativeNavigationHeader(title: "Add coffee shop", backLabel: "Back", back: {}).preferredColorScheme(.light)
}
#Preview("Native navigation dark") {
    CoffeePeekNativeNavigationHeader(title: "Add roaster", backLabel: "Back", back: {}).preferredColorScheme(.dark)
}

@MainActor
private func nativeRootHeadingPreview() -> some View {
    VStack(alignment: .leading, spacing: 0) {
        CoffeePeekNativeRootHeader(title: "Profile") {
            Image(systemName: "ellipsis").font(.system(size: 20)).frame(width: 48, height: 48)
        }
        CoffeePeekNativeRootHeader(title: "Feed") { Color.clear.frame(width: 56, height: 48) }
        CoffeePeekNativeRootHeader(title: "Settings") { EmptyView() }
    }
    .padding(.horizontal, 16)
    .background(CoffeePeekNativeStyle.background)
}

#Preview("Root headings light") {
    nativeRootHeadingPreview().preferredColorScheme(.light)
}

#Preview("Root headings dark") {
    nativeRootHeadingPreview().preferredColorScheme(.dark)
}

#Preview("Root headings large text") {
    nativeRootHeadingPreview().dynamicTypeSize(.accessibility2).preferredColorScheme(.dark)
}

/// The main action where a plain `Button` is used: a capsule 48 points high.
struct CoffeePeekProminentButtonStyle: ButtonStyle {
    var danger = false
    @Environment(\.isEnabled) private var enabled

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(CoffeePeekNativeStyle.font(.headline))
            .foregroundStyle(danger ? CoffeePeekNativeStyle.onDanger : CoffeePeekNativeStyle.onAccent)
            .padding(.horizontal, CoffeePeekTokens.spacing5)
            .frame(minHeight: CoffeePeekTokens.control)
            .background(fill(pressed: configuration.isPressed), in: Capsule())
            .contentShape(Capsule())
            .opacity(enabled ? 1 : 0.5)
    }

    private func fill(pressed: Bool) -> Color {
        if danger { return CoffeePeekNativeStyle.danger.opacity(pressed ? 0.85 : 1) }
        return pressed ? CoffeePeekNativeStyle.accentPressed : CoffeePeekNativeStyle.accent
    }
}

@MainActor
private func prominentButtonPreview() -> some View {
    VStack(spacing: 16) {
        Button("Try again") {}.buttonStyle(CoffeePeekProminentButtonStyle())
        Button("Delete") {}.buttonStyle(CoffeePeekProminentButtonStyle(danger: true))
        Button("Save") {}.buttonStyle(CoffeePeekProminentButtonStyle()).disabled(true)
    }.padding().background(CoffeePeekNativeStyle.background)
}
#Preview("Prominent buttons light") { prominentButtonPreview().preferredColorScheme(.light) }
#Preview("Prominent buttons dark") { prominentButtonPreview().preferredColorScheme(.dark) }

extension View {
    @MainActor func coffeePeekNativeInputSurface() -> some View {
        textFieldStyle(.plain).font(CoffeePeekNativeStyle.font(.body))
            .padding(.horizontal, 16).padding(.vertical, 12).frame(minHeight: CoffeePeekTokens.control)
            .foregroundStyle(CoffeePeekNativeStyle.foreground)
            .background(CoffeePeekNativeStyle.surface, in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusCard))
            .overlay { RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusCard).strokeBorder(CoffeePeekNativeStyle.border).allowsHitTesting(false) }
    }
}

@MainActor
private func nativeInputPreview() -> some View {
    VStack(alignment: .leading, spacing: 8) {
        Text("Roaster").font(CoffeePeekNativeStyle.font(.callout, weight: "Medium")).foregroundStyle(CoffeePeekNativeStyle.secondary)
        HStack {
            Image(systemName: "magnifyingglass")
            TextField("Name or roaster search", text: .constant(""))
        }.coffeePeekNativeInputSurface()
    }.padding().background(CoffeePeekNativeStyle.background)
}
#Preview("Native input light") { nativeInputPreview().preferredColorScheme(.light) }
#Preview("Native input dark") { nativeInputPreview().preferredColorScheme(.dark) }
