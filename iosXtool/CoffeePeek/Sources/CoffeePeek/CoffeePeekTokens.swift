// Generated from core/design-system/tokens.json by core/design-system/tools/generate_tokens.py. Do not edit.
import CoreGraphics

/// One set of values for the site, Android and iOS. Colors are 0xAARRGGBB.
enum CoffeePeekTokens {
    typealias ColorPair = (light: UInt32, dark: UInt32)
    typealias TextToken = (size: CGFloat, lineHeight: CGFloat, weight: Int)

    static let name = "coffeepeek."

    enum Colors {
        static let background: ColorPair = (0xFFFAFAF9, 0xFF1A1412)
        static let surface: ColorPair = (0xFFFFFFFF, 0xFF2D241F)
        static let border: ColorPair = (0xFFE7E5E4, 0xFF3D2F28)
        static let text: ColorPair = (0xFF1C1917, 0xFFFFFFFF)
        static let textSecondary: ColorPair = (0xFF6B655F, 0xFFA39E93)
        static let accent: ColorPair = (0xFFFACC15, 0xFFFACC15)
        static let accentPressed: ColorPair = (0xFFEAB308, 0xFFEAB308)
        static let accentText: ColorPair = (0xFF8C5A00, 0xFFFACC15)
        static let onAccent: ColorPair = (0xFF1A1412, 0xFF1A1412)
        static let success: ColorPair = (0xFF22C55E, 0xFF22C55E)
        static let successText: ColorPair = (0xFF166534, 0xFF22C55E)
        static let error: ColorPair = (0xFFB91C1C, 0xFFFCA5A5)
        static let danger: ColorPair = (0xFFB91C1C, 0xFFB91C1C)
        static let onDanger: ColorPair = (0xFFFFFFFF, 0xFFFFFFFF)
        static let photoBadge: ColorPair = (0xAD000000, 0xAD000000)
        static let onPhoto: ColorPair = (0xFFFFFFFF, 0xFFFFFFFF)
    }

    enum Text {
        static let title1: TextToken = (34, 41, 700)
        static let title2: TextToken = (28, 34, 700)
        static let title3: TextToken = (22, 28, 700)
        static let headline: TextToken = (17, 22, 600)
        static let body: TextToken = (17, 24, 400)
        static let callout: TextToken = (15, 20, 400)
        static let caption: TextToken = (13, 18, 400)
        static let small: TextToken = (12, 16, 500)
    }

    static let spacing1: CGFloat = 4
    static let spacing2: CGFloat = 8
    static let spacing3: CGFloat = 12
    static let spacing4: CGFloat = 16
    static let spacing5: CGFloat = 20
    static let spacing6: CGFloat = 24
    static let spacing8: CGFloat = 32
    static let spacing10: CGFloat = 40
    static let spacing12: CGFloat = 48
    static let spacing16: CGFloat = 64

    static let radiusBadge: CGFloat = 8
    static let radiusPhoto: CGFloat = 12
    static let radiusBlock: CGFloat = 16
    static let radiusCard: CGFloat = 24

    static let control: CGFloat = 48
    static let touchTarget: CGFloat = 44
}
