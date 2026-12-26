import SwiftUI

/// Safe controls over the full-window camera; the outline remains a visual aid.
struct ShelfNativeCameraChrome: View {
    let strings: ShelfNativeStrings
    let topInset: CGFloat
    let bottomInset: CGFloat
    let ready: Bool
    let capturing: Bool
    let torchAvailable: Bool
    let torch: Bool
    let showsGuide: Bool
    let close: () -> Void
    let gallery: () -> Void
    let capture: () -> Void
    let toggleTorch: () -> Void
    @State private var showsTips = false

    var body: some View {
        VStack(spacing: 0) {
            header.padding(.top, topInset + 8)
            // While the shot is taken the hint explains the wait, as on Android.
            Text(strings[capturing ? "shelf_camera_hold" : "shelf_scan_tip_whole"])
                .font(CoffeePeekNativeStyle.font(.caption, weight: "SemiBold")).multilineTextAlignment(.center)
                .padding(.horizontal, 12).padding(.vertical, 4)
                .background(CoffeePeekNativeStyle.photoBadge, in: Capsule())
                .padding(.horizontal, 16).padding(.top, 12)
            Group {
                if showsGuide { ShelfNativeCameraGuide() }
                else { Color.clear.allowsHitTesting(false) }
            }
            .padding(.horizontal, 34).padding(.vertical, 24)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            controls.padding(.horizontal, 24).padding(.top, 24).padding(.bottom, bottomInset + 24)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .foregroundStyle(.white).tint(.white).buttonStyle(.plain)
        .alert(strings["shelf_camera_how"], isPresented: $showsTips) {
            Button(strings["shelf_camera_tips_close"], role: .cancel) {}
        } message: {
            Text(["whole", "straight", "clean"].map { strings["shelf_scan_tip_\($0)"] }.joined(separator: "\n\n"))
        }
    }

    // Every control is a 48 pt target: the shape and backdrop belong to the button's label, so its padding is tappable too.
    private var header: some View {
        HStack {
            Button(action: close) { circleIcon("xmark", label: strings["shelf_add_close"]) }
            Spacer()
            Button { showsTips = true } label: {
                Text(strings["shelf_camera_how"]).font(CoffeePeekNativeStyle.font(.callout, weight: "SemiBold")).padding(.horizontal, 16)
                    .frame(minHeight: 48).background(CoffeePeekNativeStyle.photoBadge, in: Capsule()).contentShape(Capsule())
            }
            if torchAvailable {
                Button(action: toggleTorch) {
                    circleIcon(torch ? "bolt.fill" : "bolt.slash", label: strings["shelf_camera_flash"],
                        fill: torch ? CoffeePeekNativeStyle.accent : CoffeePeekNativeStyle.photoBadge)
                        .foregroundStyle(torch ? CoffeePeekNativeStyle.onAccent : .white)
                }
                .accessibilityValue(strings[torch ? "shelf_camera_flash_on" : "shelf_camera_flash_off"])
            }
        }.padding(.horizontal, 8)
    }

    private func circleIcon(_ symbol: String, label: String, fill: Color = CoffeePeekNativeStyle.photoBadge) -> some View {
        Label(label, systemImage: symbol).labelStyle(.iconOnly).frame(width: 48, height: 48)
            .background(fill, in: Circle()).contentShape(Circle())
    }

    private var controls: some View {
        HStack {
            Button(action: gallery) {
                Label(strings["shelf_scan_gallery"], systemImage: "photo.on.rectangle").labelStyle(.iconOnly)
                    .frame(width: 48, height: 48)
                    .background(CoffeePeekNativeStyle.photoBadge, in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusPhoto))
                    .contentShape(RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusPhoto))
            }
            .disabled(capturing)
            Spacer()
            shutter
            Spacer()
            Color.clear.frame(width: 48, height: 48)
        }
    }

    /// Dimmed until the camera runs; while a shot is taken the loader circles the shutter instead of the viewfinder.
    private var shutter: some View {
        Button(action: capture) {
            ZStack {
                Circle().stroke(.white, lineWidth: 4).padding(2)
                Circle().fill(.white).padding(capturing ? 14 : 9)
                if capturing { CoffeePeekNativeLoader(label: strings["shelf_camera_hold"], size: 76) }
            }
            .frame(width: 76, height: 76).contentShape(Circle())
        }
        .opacity(ready ? 1 : 0.4)
        .accessibilityLabel(strings["shelf_camera_shutter"]).disabled(!ready || capturing)
    }
}

@MainActor
private func cameraChromePreview(dark: Bool, capturing: Bool = false) -> some View {
    ShelfNativeCameraChrome(strings: ShelfNativeStrings("ru"), topInset: 44, bottomInset: 34,
        ready: true, capturing: capturing, torchAvailable: true, torch: false, showsGuide: true,
        close: {}, gallery: {}, capture: {}, toggleTorch: {})
        .frame(width: 360, height: 780).background(Color.gray).preferredColorScheme(dark ? .dark : .light)
}

#Preview("Shelf camera chrome light") { cameraChromePreview(dark: false) }
#Preview("Shelf camera chrome dark") { cameraChromePreview(dark: true) }
#Preview("Shelf camera capturing light") { cameraChromePreview(dark: false, capturing: true) }
#Preview("Shelf camera capturing dark") { cameraChromePreview(dark: true, capturing: true) }
