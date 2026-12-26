import SwiftUI

/// Apple's system button takes its language from iOS, not from the app's own language setting,
/// so this follows Apple's custom-button rules: Apple logo, system font, black or white fill.
struct CoffeePeekAppleSignInButton: View {
    let title: String
    let action: () -> Void
    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        Button(action: action) {
            HStack(spacing: 6) {
                Image(systemName: "apple.logo").accessibilityHidden(true)
                Text(title)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .font(.system(.title3, weight: .medium))
            .padding(.horizontal, 16)
            .padding(.vertical, 8)
            .frame(maxWidth: .infinity, minHeight: 48)
            .foregroundStyle(colorScheme == .dark ? .black : .white)
            .background(colorScheme == .dark ? .white : .black, in: Capsule())
            .contentShape(Capsule())
        }
        .buttonStyle(CoffeePeekAppleSignInButtonStyle())
    }
}

private struct CoffeePeekAppleSignInButtonStyle: ButtonStyle {
    @Environment(\.isEnabled) private var isEnabled

    func makeBody(configuration: Configuration) -> some View {
        configuration.label.opacity(!isEnabled ? 0.55 : configuration.isPressed ? 0.8 : 1)
    }
}

@MainActor
private func appleSignInButtonPreview() -> some View {
    VStack(spacing: 16) {
        CoffeePeekAppleSignInButton(title: "Sign in with Apple", action: {})
        CoffeePeekAppleSignInButton(title: "Войти через Apple", action: {}).disabled(true)
    }
    .padding(24)
    .background(CoffeePeekNativeStyle.background)
}

#Preview("Apple sign-in light") {
    appleSignInButtonPreview().preferredColorScheme(.light)
}

#Preview("Apple sign-in dark") {
    appleSignInButtonPreview().preferredColorScheme(.dark)
}
