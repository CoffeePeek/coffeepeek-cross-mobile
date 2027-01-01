import SwiftUI

/// Soft metal tints around a light disc, the same in both themes, so the number is always dark.
struct ProfileRankMedal: View {
    enum Metal {
        case pearl, gold, silver, bronze

        /// The first three places have their own metal; later ones have none.
        static func place(_ rank: Int) -> Metal? {
            switch rank {
            case 1: .gold
            case 2: .silver
            case 3: .bronze
            default: nil
            }
        }

        fileprivate var rim: UInt32 {
            switch self {
            case .pearl: 0xC9CDD5
            case .gold: 0xD9A514
            case .silver: 0xAEB4BE
            case .bronze: 0xB9743F
            }
        }

        fileprivate var tints: [UInt32] {
            switch self {
            case .pearl: [0xF7F8FA, 0xC9EFD8, 0xFBFBFC, 0xD6D0F6, 0xF3F4F7, 0xFBD3DA, 0xFCFCFD, 0xC6E2FA, 0xF7F8FA]
            case .gold: [0xFFF3C4, 0xFFD84A, 0xFFF8DC, 0xF5BE2E, 0xFFF1B8, 0xFFD23F, 0xFFF3C4]
            case .silver: [0xFAFBFC, 0xD3D8E0, 0xFFFFFF, 0xBFC6D0, 0xF4F6F8, 0xCDD3DB, 0xFAFBFC]
            case .bronze: [0xFBE3CF, 0xE3A577, 0xFDEEE1, 0xD48F5C, 0xF8DAC2, 0xE0A070, 0xFBE3CF]
            }
        }
    }

    let rank: Int
    var metal: Metal = .pearl

    var body: some View {
        Text(rank.formatted()).font(CoffeePeekNativeStyle.font(.callout, weight: "Bold"))
            .foregroundStyle(CoffeePeekNativeStyle.color(0x1A1412))
            .lineLimit(1)
            .padding(.horizontal, 6)
            .frame(minWidth: 38, minHeight: 38)
            .background(AngularGradient(colors: metal.tints.map { CoffeePeekNativeStyle.color($0) }, center: .center), in: Capsule())
            .overlay { Capsule().strokeBorder(CoffeePeekNativeStyle.color(metal.rim)) }
    }
}

@MainActor
private func profileRankMedalPreview() -> some View {
    HStack {
        ForEach(1..<4) { ProfileRankMedal(rank: $0, metal: .place($0) ?? .pearl) }
        ProfileRankMedal(rank: 1204)
    }.padding().background(CoffeePeekNativeStyle.background)
}
#Preview("Rank medals light") { profileRankMedalPreview().preferredColorScheme(.light) }
#Preview("Rank medals dark") { profileRankMedalPreview().preferredColorScheme(.dark) }
