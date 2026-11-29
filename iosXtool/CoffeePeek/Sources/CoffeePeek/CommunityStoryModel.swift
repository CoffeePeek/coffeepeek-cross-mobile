import ComposeApp
import SwiftUI
import UIKit

@MainActor
final class CommunityStoryModel: ObservableObject {
    let source: IosCommunityStory
    @Published var active = true
    @Published private(set) var format = 0
    @Published private(set) var brewImages: [UIImage] = []
    private var artworkRequest: IosCommunityCardObservation?
    @Published private(set) var page: IosCommunityStoryPage?
    @Published private(set) var images: [String: UIImage] = [:]
    @Published var busy = false
    @Published var message: String?
    @Published var activity: CommunityStoryActivityItems?
    private var observation: IosCommunityCardObservation?
    private var requests: [IosCommunityCardObservation] = []
    private var generation = 0
    private var timeout: Task<Void, Never>?

    init(source: IosCommunityStory) {
        self.source = source
        format = UITraitCollection.current.userInterfaceStyle == .dark ? 2 : 0
        rebuild()
    }
    isolated deinit {
        artworkRequest?.cancel()
        observation?.cancel()
        requests.forEach { $0.cancel() }
        timeout?.cancel()
    }
    func label(_ key: String) -> String { source.label(key: key) }
    func observe() {
        guard observation == nil else { return }
        loadArtwork()
        active = source.current().active
        observation = source.observe { [weak self] state in
            guard let self else { return }
            active = state.active
            if !active { clearImages(); activity = nil }
        }
    }
    func close() { clearImages(); source.close(); active = false }
    func selectFormat(_ value: Int) {
        guard !busy, (0..<4).contains(value) else { return }
        format = value
        if ready || message != label("failed") { message = nil }
    }
    private func rebuild() {
        page = source.page(availableHeight: CommunityStoryCardData(source: source).availableHeight) { text in
            let height = (text as NSString).boundingRect(with: CGSize(width: 848, height: CGFloat.greatestFiniteMagnitude),
                options: [.usesLineFragmentOrigin, .usesFontLeading],
                attributes: [.font: CoffeePeekNativeStyle.fixedFont(40)], context: nil).height
            return KotlinDouble(double: Double(ceil(height)))
        }
        loadImages()
    }
    private func clearImages() {
        generation += 1
        timeout?.cancel()
        requests.forEach { $0.cancel() }
        requests = []
        images = [:]
    }
    private func loadImages() {
        clearImages()
        guard let page, source.current().active else { return }
        let token = generation
        let urls = Array(Set(page.photos + [source.avatar, source.bagUrl].compactMap { $0 }))
        requests = urls.map { url in
            source.loadImage(url: url) { [weak self] image in
                guard let self, generation == token, source.current().active else { return }
                images[url] = image
            }
        }
        timeout = Task { [weak self] in
            try? await Task.sleep(for: .seconds(12))
            guard !Task.isCancelled, let self, generation == token, active, !ready else { return }
            message = label("failed")
        }
    }
    private func loadArtwork() {
        artworkRequest?.cancel()
        artworkRequest = source.loadBrewImages { [weak self] images in
            guard let self else { return }
            brewImages = images
            if images.isEmpty { message = label("failed") }
        }
    }
    func retry() { message = nil; loadImages(); if brewImages.isEmpty { loadArtwork() } }
    var ready: Bool {
        source.current().active && (format % 2 == 0 || !brewImages.isEmpty) &&
            page != nil && ((page?.photos ?? []) + [source.bagUrl].compactMap { $0 }).allSatisfy { images[$0] != nil }
    }
    var canvas: CommunityStoryCanvas { canvas(style: format) }
    func canvas(style: Int) -> CommunityStoryCanvas {
        CommunityStoryCanvas(data: CommunityStoryCardData(source: source), note: page?.note ?? "",
            photoUrls: page?.photos ?? [], images: images, dark: style >= 2, patterned: style % 2 == 1, brewImages: brewImages,
            photoHeight: CGFloat(page?.photoHeight ?? 544))
    }
}
