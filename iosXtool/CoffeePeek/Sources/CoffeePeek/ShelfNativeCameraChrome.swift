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
            Text(strings["shelf_scan_tip_whole"])
                .font(.footnote.weight(.semibold)).multilineTextAlignment(.center)
                .padding(.horizontal, 12).padding(.vertical, 4)
                .background(.black.opacity(0.55), in: Capsule())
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

    private var header: some View {
        HStack {
            Button(action: close) {
                Label(strings["shelf_add_close"], systemImage: "xmark").labelStyle(.iconOnly).frame(width: 44, height: 44)
            }.background(.black.opacity(0.55), in: Circle())
            Spacer()
            Button(strings["shelf_camera_how"]) { showsTips = true }
                .font(.subheadline.weight(.semibold)).padding(.horizontal, 14).frame(minHeight: 44)
                .background(.black.opacity(0.55), in: Capsule())
            if torchAvailable {
                Button(action: toggleTorch) {
                    Label(strings["shelf_camera_flash"], systemImage: torch ? "bolt.fill" : "bolt.slash")
                        .labelStyle(.iconOnly).frame(width: 44, height: 44)
                }
                .foregroundStyle(torch ? Color.black : Color.white)
                .background(torch ? CoffeePeekNativeStyle.accent : .black.opacity(0.55), in: Circle())
            }
        }.padding(.horizontal, 8)
    }

    private var controls: some View {
        HStack {
            Button(action: gallery) {
                Label(strings["shelf_scan_gallery"], systemImage: "photo.on.rectangle")
                    .labelStyle(.iconOnly).frame(width: 48, height: 48)
            }
            .background(.black.opacity(0.55), in: RoundedRectangle(cornerRadius: 12))
            .disabled(capturing)
            Spacer()
            Button(action: capture) {
                Circle().fill(.white).padding(5).overlay(Circle().stroke(.white, lineWidth: 3))
                    .frame(width: 68, height: 68).background(.black.opacity(0.35), in: Circle())
            }.accessibilityLabel(strings["shelf_camera_shutter"]).disabled(!ready || capturing)
            Spacer()
            Color.clear.frame(width: 48, height: 48)
        }
    }
}

@MainActor
private func cameraChromePreview(dark: Bool) -> some View {
    ShelfNativeCameraChrome(strings: ShelfNativeStrings("ru"), topInset: 44, bottomInset: 34,
        ready: true, capturing: false, torchAvailable: true, torch: false, showsGuide: true,
        close: {}, gallery: {}, capture: {}, toggleTorch: {})
        .frame(width: 360, height: 780).background(Color.gray).preferredColorScheme(dark ? .dark : .light)
}

#Preview("Shelf camera chrome light") { cameraChromePreview(dark: false) }
#Preview("Shelf camera chrome dark") { cameraChromePreview(dark: true) }
