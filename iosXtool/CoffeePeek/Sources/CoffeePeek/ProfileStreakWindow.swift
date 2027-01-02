import SwiftUI

/// What the streak card means: a small glass card over the dimmed profile and its tab bar.
/// It pops in and settles with a slight tilt; with reduced motion it only fades.
struct ProfileStreakWindow: View {
    let weeks: Int
    let strings: OwnProfileStrings
    let dismiss: () -> Void
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var shown = false
    @State private var closing = false

    var body: some View {
        ZStack {
            Color.black.opacity(shown ? 0.32 : 0)
                .ignoresSafeArea()
                .contentShape(Rectangle())
                .onTapGesture(perform: close)
                .accessibilityElement()
                .accessibilityLabel(strings["profile_close"])
                .accessibilityAddTraits(.isButton)
                .accessibilitySortPriority(-1)
            ProfileStreakCard(weeks: weeks, strings: strings)
                .rotationEffect(.degrees(reduceMotion || shown ? -3 : 5))
                .scaleEffect(reduceMotion || shown ? 1 : 0.78)
                .opacity(shown ? 1 : 0)
                .padding(24)
        }
        .accessibilityAddTraits(.isModal)
        .accessibilityAction(.escape, close)
        .onAppear {
            withAnimation(reduceMotion ? .easeOut(duration: 0.15) : .spring(response: 0.42, dampingFraction: 0.68)) { shown = true }
        }
    }

    private func close() {
        guard !closing else { return }
        closing = true
        withAnimation(.easeIn(duration: 0.17)) { shown = false } completion: { dismiss() }
    }
}

private struct ProfileStreakCard: View {
    let weeks: Int
    let strings: OwnProfileStrings

    var body: some View {
        ViewThatFits(in: .vertical) {
            content
            ScrollView { content }
        }
        .frame(maxWidth: 340)
        .profileStreakGlass(in: RoundedRectangle(cornerRadius: 28, style: .continuous))
        .shadow(color: .black.opacity(0.18), radius: 16, y: 8)
    }

    private var content: some View {
        VStack(spacing: 12) {
            flame
            Text(String(format: strings["profile_streak_title"], weeks, strings.weeks(weeks)))
                .font(CoffeePeekNativeStyle.font(.title2, weight: "Bold")).padding(.top, 4)
                .accessibilityAddTraits(.isHeader)
            Text(strings["profile_streak_message"]).font(CoffeePeekNativeStyle.font(.callout))
        }
        .multilineTextAlignment(.center)
        .fixedSize(horizontal: false, vertical: true)
        .foregroundStyle(CoffeePeekNativeStyle.foreground)
        .frame(maxWidth: .infinity)
        .padding(.horizontal, 24).padding(.vertical, 32)
    }

    private var flame: some View {
        Image(systemName: weeks > 0 ? "flame.fill" : "flame").font(.system(size: 36))
            .foregroundStyle(weeks > 0 ? CoffeePeekNativeStyle.onAccent : CoffeePeekNativeStyle.foreground)
            .frame(width: 76, height: 76)
            .background(weeks > 0 ? CoffeePeekNativeStyle.accent : CoffeePeekNativeStyle.surface, in: Circle())
            .overlay { Circle().strokeBorder(weeks > 0 ? CoffeePeekNativeStyle.accent : CoffeePeekNativeStyle.border) }
            .shadow(color: .black.opacity(0.16), radius: 6, y: 3)
            .accessibilityHidden(true)
    }
}

/// The card animates itself, so the full-screen cover under it must not slide.
@MainActor
func withoutCoverMotion(_ change: () -> Void) {
    var still = Transaction()
    still.disablesAnimations = true
    withTransaction(still, change)
}

extension View {
    /// A tint of the surface keeps the text readable over photos in both themes.
    @ViewBuilder
    fileprivate func profileStreakGlass<S: Shape>(in shape: S) -> some View {
        if #available(iOS 26.0, *) {
            self.glassEffect(.regular.tint(CoffeePeekNativeStyle.surface.opacity(0.4)), in: shape)
        } else {
            self.background(.regularMaterial, in: shape)
        }
    }

    /// Nil closes the window. It covers the tab bar too; change `weeks` inside `withoutCoverMotion`.
    func profileStreakWindow(_ weeks: Int?, strings: OwnProfileStrings, dismiss: @escaping () -> Void) -> some View {
        fullScreenCover(isPresented: Binding(get: { weeks != nil }, set: { if !$0 { dismiss() } })) {
            ProfileStreakWindow(weeks: weeks ?? 0, strings: strings, dismiss: dismiss)
                .presentationBackground(.clear)
        }
    }
}

@MainActor
private func profileStreakPreview(_ weeks: Int) -> some View {
    ProfileStreakWindow(weeks: weeks, strings: OwnProfileStrings(languageTag: "ru"), dismiss: {})
        .background(CoffeePeekNativeStyle.background)
}
#Preview("Streak window light") { profileStreakPreview(12).preferredColorScheme(.light) }
#Preview("Streak window dark") { profileStreakPreview(0).preferredColorScheme(.dark) }
