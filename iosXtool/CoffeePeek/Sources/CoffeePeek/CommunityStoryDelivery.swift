import SwiftUI
import UIKit
import Photos

enum CommunityStoryDestination { case instagram, save, more }
struct CommunityStoryActivityItems: Identifiable {
    let id = UUID()
    let items: [Any]
}

@MainActor
extension CommunityStoryModel {
    func send(_ destination: CommunityStoryDestination) async {
        guard ready, !busy else { return }
        busy = true
        message = nil
        defer { busy = false }
        let renderer = ImageRenderer(content: canvas)
        renderer.scale = 1
        guard let image = renderer.uiImage, let png = image.pngData(), source.current().active else {
            message = label("failed")
            return
        }
        switch destination {
        case .save: await saveStory(png)
        case .instagram:
            if !(await instagramStory(png)) && source.current().active {
                activity = CommunityStoryActivityItems(items: [image, source.caption])
            }
        case .more: activity = CommunityStoryActivityItems(items: [image, source.caption])
        }
    }

    private func saveStory(_ png: Data) async {
        let status = await PHPhotoLibrary.requestAuthorization(for: .addOnly)
        guard source.current().active else { return }
        guard status == .authorized || status == .limited else { message = label("failed"); return }
        do {
            try await PHPhotoLibrary.shared().performChanges {
                PHAssetCreationRequest.forAsset().addResource(with: .photo, data: png, options: nil)
            }
            if source.current().active { message = label("saved") }
        } catch { if source.current().active { message = label("failed") } }
    }

    private func instagramStory(_ png: Data) async -> Bool {
        guard let appID = Bundle.main.object(forInfoDictionaryKey: "FacebookAppID") as? String,
              let url = URL(string: "instagram-stories://share?source_application=\(appID)"),
              UIApplication.shared.canOpenURL(url), source.current().active else { return false }
        UIPasteboard.general.setItems([["com.instagram.sharedSticker.backgroundImage": png]],
            options: [.expirationDate: Date().addingTimeInterval(300), .localOnly: true])
        return await UIApplication.shared.open(url)
    }
}

struct CommunityStoryActivity: UIViewControllerRepresentable {
    let items: [Any]
    func makeUIViewController(context: Context) -> UIActivityViewController {
        UIActivityViewController(activityItems: items, applicationActivities: nil)
    }
    func updateUIViewController(_ uiViewController: UIActivityViewController, context: Context) {}
}
