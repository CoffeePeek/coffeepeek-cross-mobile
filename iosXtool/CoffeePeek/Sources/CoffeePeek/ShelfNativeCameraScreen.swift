import ComposeApp
import SwiftUI
import UIKit

@MainActor
private final class ShelfNativeCameraModel: ObservableObject {
    let screen: IosShelfScreen
    @Published var camera: IosShelfNativeCamera?
    @Published var state: IosShelfCameraState?
    private var observation: IosShelfObservation?
    init(screen: IosShelfScreen) { self.screen = screen }
    func start() {
        guard camera == nil else { return }
        camera = screen.startCamera()
        state = camera?.current()
        observation = camera?.observe { [weak self] in self?.state = $0 }
    }
    func stop() { observation?.cancel(); observation = nil; screen.stopCamera(); camera = nil; state = nil }
    isolated deinit { observation?.cancel(); camera?.close() }
}

struct ShelfNativeCameraScreen: View {
    @ObservedObject var model: ShelfNativeModel
    @StateObject private var cameraModel: ShelfNativeCameraModel
    @State private var suggestFlash = false
    @Environment(\.scenePhase) private var phase
    private var strings: ShelfNativeStrings { model.strings }
    init(model: ShelfNativeModel) {
        self.model = model
        _cameraModel = StateObject(wrappedValue: ShelfNativeCameraModel(screen: model.screen))
    }
    var body: some View {
        GeometryReader { viewport in
            ZStack {
                viewfinder
                controls(top: viewport.safeAreaInsets.top, bottom: viewport.safeAreaInsets.bottom)
                if suggestFlash && cameraModel.state?.torchAvailable == true && cameraModel.state?.torch == false {
                    VStack {
                        Button { cameraModel.camera?.torch() } label: {
                            Text(strings["shelf_flash_suggest"]).padding(.horizontal, 16).frame(minHeight: 48)
                                .background(.black.opacity(0.65), in: Capsule()).contentShape(Capsule())
                        }.buttonStyle(.plain)
                        Spacer()
                    }.padding(.top, viewport.safeAreaInsets.top + 140)
                }
                if let message = model.state.add?.message {
                    VStack {
                        Spacer()
                        ShelfNativeStatus(message: strings.addMessage(message), retry: strings["shelf_sheet_close"]) { model.action("dismiss") }
                            .background(.black.opacity(0.85), in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusBlock))
                            .padding(.horizontal, 16).padding(.bottom, viewport.safeAreaInsets.bottom + 120)
                    }
                }
            }.ignoresSafeArea(.container)
        }
        .foregroundStyle(.white).tint(.white).background(Color.black.ignoresSafeArea()).preferredColorScheme(.dark)
        .task(id: cameraModel.state?.torch) {
            suggestFlash = false
            guard cameraModel.state?.torch != true else { return }
            var darkFrames = 0
            for _ in 0..<8 {
                do { try await Task.sleep(for: .milliseconds(1500)) } catch { return }
                darkFrames = cameraModel.camera?.lowLight() == true ? darkFrames + 1 : 0
                if darkFrames >= 2 { suggestFlash = true; return }
            }
        }
        .onAppear(perform: cameraModel.start).onDisappear(perform: cameraModel.stop)
        .onChange(of: phase) { _, value in if value == .active { cameraModel.start() } else { cameraModel.stop() } }
    }

    private var viewfinder: some View {
        GeometryReader { viewport in
            ZStack {
                if let camera = cameraModel.camera { ShelfNativeViewfinder(camera: camera) }
                focus(in: viewport.size)
                if cameraModel.state?.status != "Ready" {
                    ShelfNativeCameraStatus(status: cameraModel.state?.status, strings: strings, allow: { cameraModel.camera?.allow() })
                }
            }
            .contentShape(Rectangle())
            .onTapGesture(coordinateSpace: .local) { point in
                guard viewport.size.width > 0, viewport.size.height > 0 else { return }
                cameraModel.camera?.focus(x: Float(point.x / viewport.size.width), y: Float(point.y / viewport.size.height))
            }
        }
    }

    private func controls(top: CGFloat, bottom: CGFloat) -> some View {
        ShelfNativeCameraChrome(strings: strings, topInset: top, bottomInset: bottom,
            ready: cameraModel.state?.status == "Ready", capturing: cameraModel.state?.capturing == true,
            torchAvailable: cameraModel.state?.torchAvailable == true, torch: cameraModel.state?.torch == true,
            showsGuide: cameraModel.state?.status != "Denied" && cameraModel.state?.status != "Unavailable",
            close: { model.action("closeCamera") }, gallery: { model.screen.gallery() },
            capture: { cameraModel.camera?.capture() }, toggleTorch: { cameraModel.camera?.torch() })
    }

    @ViewBuilder private func focus(in size: CGSize) -> some View {
        if let state = cameraModel.state, let x = state.focusX, let y = state.focusY {
            RoundedRectangle(cornerRadius: 4).stroke(state.sharp?.boolValue == false ? .white : .yellow, lineWidth: 2)
                .frame(width: 56, height: 56).position(x: CGFloat(x.floatValue) * size.width, y: CGFloat(y.floatValue) * size.height)
        }
    }

}

private struct ShelfNativeCameraStatus: View {
    let status: String?
    let strings: ShelfNativeStrings
    let allow: () -> Void
    @ViewBuilder var body: some View {
        if status == "Denied" {
            VStack(spacing: 12) {
                Text(strings["shelf_camera_denied"]).font(CoffeePeekNativeStyle.font(.headline))
                Text(strings["shelf_camera_denied_body"])
                Button(strings["shelf_camera_allow"], action: allow).buttonStyle(.bordered)
            }.padding().multilineTextAlignment(.center).background(.black.opacity(0.8))
        } else if status == "Unavailable" { Text(strings["shelf_camera_unavailable"]).padding() }
        else { CoffeePeekNativeLoader(label: strings["shelf_scan_camera"], color: .white, size: 24) }
    }
}

private struct ShelfNativeViewfinder: UIViewRepresentable {
    let camera: IosShelfNativeCamera
    func makeUIView(context: Context) -> UIView { camera.view() }
    func updateUIView(_ uiView: UIView, context: Context) {}
}

#Preview("Camera permission light") {
    ShelfNativeCameraStatus(status: "Denied", strings: ShelfNativeStrings("ru"), allow: {})
        .foregroundStyle(.white).background(.black).preferredColorScheme(.light)
}
#Preview("Camera permission dark") {
    ShelfNativeCameraStatus(status: "Denied", strings: ShelfNativeStrings("ru"), allow: {})
        .foregroundStyle(.white).background(.black).preferredColorScheme(.dark)
}
