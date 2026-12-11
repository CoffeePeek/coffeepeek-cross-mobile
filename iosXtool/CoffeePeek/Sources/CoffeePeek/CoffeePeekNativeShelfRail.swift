import SwiftUI

/// The decorative glass rail bags stand on; shared by the user's shelf and roaster coffee shelves.
struct CoffeePeekNativeShelfRail: View {
    var body: some View {
        Color.clear.discoveryGlass(in: RoundedRectangle(cornerRadius: 10))
            .overlay { RoundedRectangle(cornerRadius: 10).strokeBorder(.white.opacity(0.6), lineWidth: 0.75) }
            .overlay {
                HStack {
                    fastener
                    Spacer()
                    fastener
                }.padding(.horizontal, 14)
            }
            .shadow(color: .black.opacity(0.16), radius: 10, x: 0, y: 8)
            .accessibilityHidden(true)
    }

    private var fastener: some View {
        Circle().fill(LinearGradient(colors: [.white.opacity(0.9), .gray.opacity(0.6)],
                                    startPoint: .topLeading, endPoint: .bottomTrailing))
            .overlay { Capsule().fill(.black.opacity(0.5)).frame(width: 5.5, height: 1).rotationEffect(.degrees(-45)) }
            .overlay { Circle().stroke(.white.opacity(0.5), lineWidth: 0.5) }
            .frame(width: 9, height: 9).shadow(color: .black.opacity(0.25), radius: 1, y: 1)
    }
}

#Preview("Glass rail light") {
    CoffeePeekNativeShelfRail().frame(height: 32).padding(24)
        .background(CoffeePeekNativeStyle.background).preferredColorScheme(.light)
}
#Preview("Glass rail dark") {
    CoffeePeekNativeShelfRail().frame(height: 32).padding(24)
        .background(CoffeePeekNativeStyle.background).preferredColorScheme(.dark)
}
