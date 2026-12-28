import ComposeApp
import SwiftUI
import UIKit

@MainActor
func makeShopPhotoOverlayController(album: IosPhotoViewer, languageTag: String, dismiss: @escaping () -> KotlinUnit) -> UIViewController {
    let controller = UIHostingController(rootView: Color.clear
        .coffeePeekPhotoViewer(album, languageTag: languageTag, onDismiss: { _ = dismiss() }))
    controller.view.backgroundColor = .clear
    return controller
}

@MainActor
func makeShopDetailNoticeController(notice: IosShopDetailNotice) -> UIViewController {
    let controller = UIHostingController(rootView: ShopDetailToastView(message: notice.message,
        dismissLabel: notice.dismissLabel, dismiss: { notice.dismiss() }))
    controller.view.backgroundColor = .clear
    return controller
}

@MainActor
func makeShopDetailErrorController(error: IosShopDetailSessionError) -> UIViewController {
    UIHostingController(rootView: ShopDetailSessionErrorView(title: error.title, retry: error.retry, back: error.back,
        onRetry: { error.onRetry() }, onBack: { error.onBack() }))
}

struct ShopDetailToastView: View {
    let message: String
    let dismissLabel: String
    let dismiss: () -> Void

    var body: some View {
        HStack(spacing: 12) {
            Text(message).font(CoffeePeekNativeStyle.font(.callout)).frame(maxWidth: .infinity, alignment: .leading)
            Button(action: dismiss) { Image(systemName: "xmark").frame(width: 44, height: 44) }
                .accessibilityLabel(dismissLabel)
        }.padding(12).background(CoffeePeekNativeStyle.surface, in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusBlock))
            .overlay { RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusBlock).stroke(CoffeePeekNativeStyle.border, lineWidth: 1) }
            .foregroundStyle(CoffeePeekNativeStyle.foreground).padding(.horizontal, 16)
            .task(id: message) {
                do { try await Task.sleep(for: .seconds(4)) } catch { return }
                dismiss()
            }
    }
}

private struct ShopDetailSessionErrorView: View {
    let title: String
    let retry: String
    let back: String
    let onRetry: () -> Void
    let onBack: () -> Void

    var body: some View {
        VStack(spacing: 20) {
            Text(title).font(CoffeePeekNativeStyle.font(.title3))
            CoffeePeekNativeActionButton(title: retry, action: onRetry)
            Button(back, action: onBack)
        }.padding(24).frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(CoffeePeekNativeStyle.background).foregroundStyle(CoffeePeekNativeStyle.foreground)
    }
}

#Preview("Shop session error light") {
    ShopDetailSessionErrorView(title: "Couldn’t load the coffee shop", retry: "Retry", back: "Back", onRetry: {}, onBack: {})
        .preferredColorScheme(.light)
}
#Preview("Shop session error dark") {
    ShopDetailSessionErrorView(title: "Couldn’t load the coffee shop", retry: "Retry", back: "Back", onRetry: {}, onBack: {})
        .preferredColorScheme(.dark)
}

#Preview("Shop message light") {
    ShopDetailToastView(message: "Number copied", dismissLabel: "Close", dismiss: {}).preferredColorScheme(.light)
}
#Preview("Shop message dark") {
    ShopDetailToastView(message: "Number copied", dismissLabel: "Close", dismiss: {}).preferredColorScheme(.dark)
}

/** Native Liquid Glass for shop photo controls; earlier iOS versions use system material. */
extension View {
    @ViewBuilder func shopDetailGlassCircle() -> some View {
        if #available(iOS 26.0, *) {
            self.glassEffect(.regular.interactive(), in: Circle())
        } else {
            self.background(.ultraThinMaterial, in: Circle())
        }
    }

    @ViewBuilder func shopDetailGlassPrimary() -> some View {
        if #available(iOS 26.0, *) {
            self.glassEffect(.regular.tint(CoffeePeekNativeStyle.accent).interactive(), in: Capsule())
        } else {
            self.background(CoffeePeekNativeStyle.accent, in: Capsule())
        }
    }
}

#Preview("Shop glass control light") {
    Button {} label: { Image(systemName: "chevron.left").frame(width: 48, height: 48) }
        .buttonStyle(.plain).shopDetailGlassCircle().padding().preferredColorScheme(.light)
}
#Preview("Shop glass control dark") {
    Button {} label: { Image(systemName: "chevron.left").frame(width: 48, height: 48) }
        .buttonStyle(.plain).shopDetailGlassCircle().padding().preferredColorScheme(.dark)
}
