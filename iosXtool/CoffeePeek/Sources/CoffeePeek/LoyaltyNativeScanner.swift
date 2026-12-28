import AVFoundation
import SwiftUI
import VisionKit

/// Reads one QR and reports its text; what the text means is decided by the shared code.
struct LoyaltyNativeScanner: View {
    let strings: CheckInNativeStrings
    let close: () -> Void
    let receive: (String) -> Void
    @State private var allowed: Bool?
    @Environment(\.openURL) private var openURL

    var body: some View {
        NavigationStack {
            Group {
                switch allowed {
                case .none: ProgressView()
                case .some(false): refusal
                case .some(true): camera
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(CoffeePeekNativeStyle.background.ignoresSafeArea())
            .navigationTitle(strings["loyalty_scanner_title"])
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(strings["loyalty_close"], systemImage: "xmark", action: close).labelStyle(.iconOnly)
                }
            }
        }
        .font(CoffeePeekNativeStyle.font(.body))
        .foregroundStyle(CoffeePeekNativeStyle.foreground).tint(CoffeePeekNativeStyle.accent)
        .task { allowed = await AVCaptureDevice.requestAccess(for: .video) }
    }

    private var refusal: some View {
        VStack(spacing: 16) {
            Text(strings["loyalty_camera_reason"]).multilineTextAlignment(.center)
            CoffeePeekNativeActionButton(title: strings["loyalty_camera_permission"]) {
                if let settings = URL(string: UIApplication.openSettingsURLString) { openURL(settings) }
            }
        }.padding(24)
    }

    @ViewBuilder private var camera: some View {
        if DataScannerViewController.isSupported && DataScannerViewController.isAvailable {
            LoyaltyQrReader(receive: receive).ignoresSafeArea(edges: .bottom)
                .overlay(alignment: .bottom) {
                    Text(strings["loyalty_scanner_hint"]).multilineTextAlignment(.center).padding(16)
                        .background(CoffeePeekNativeStyle.surface, in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusBlock)).padding(24)
                }
        } else {
            Text(strings["loyalty_camera_unavailable"]).multilineTextAlignment(.center).padding(24)
        }
    }
}

private struct LoyaltyQrReader: UIViewControllerRepresentable {
    let receive: (String) -> Void

    func makeCoordinator() -> Coordinator { Coordinator(receive: receive) }

    func makeUIViewController(context: Context) -> DataScannerViewController {
        let scanner = DataScannerViewController(recognizedDataTypes: [.barcode(symbologies: [.qr])],
                                               qualityLevel: .balanced, recognizesMultipleItems: false,
                                               isHighlightingEnabled: true)
        scanner.delegate = context.coordinator
        try? scanner.startScanning()
        return scanner
    }

    func updateUIViewController(_ controller: DataScannerViewController, context: Context) {}

    static func dismantleUIViewController(_ scanner: DataScannerViewController, coordinator: Coordinator) {
        scanner.stopScanning()
    }

    final class Coordinator: NSObject, DataScannerViewControllerDelegate {
        private let receive: (String) -> Void
        init(receive: @escaping (String) -> Void) { self.receive = receive }

        func dataScanner(_ scanner: DataScannerViewController, didAdd addedItems: [RecognizedItem], allItems: [RecognizedItem]) {
            for item in addedItems {
                guard case let .barcode(barcode) = item, let text = barcode.payloadStringValue else { continue }
                scanner.stopScanning()
                receive(text)
                return
            }
        }
    }
}
