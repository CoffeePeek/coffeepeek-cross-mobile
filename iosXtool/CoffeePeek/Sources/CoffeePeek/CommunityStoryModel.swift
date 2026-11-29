import ComposeApp
import SwiftUI
import UIKit

@MainActor
final class CommunityStoryModel: ObservableObject {
    let source: IosCommunityStory
    @Published var active = true
    @Published var dark = false
    @Published private(set) var format = 1
    @Published private(set) var page = 0
    @Published private(set) var pages: [IosCommunityStoryPage] = []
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
        dark = UITraitCollection.current.userInterfaceStyle == .dark
        if source.photos.isEmpty { format = 0 }
        rebuild()
    }
    isolated deinit {
        observation?.cancel()
        requests.forEach { $0.cancel() }
        timeout?.cancel()
    }
    func label(_ key: String) -> String { source.label(key: key) }
    func observe() {
        guard observation == nil else { return }
        active = source.current().active
        observation = source.observe { [weak self] state in
            guard let self else { return }
            active = state.active
            if !active { clearImages(); activity = nil }
        }
    }
    func close() { clearImages(); source.close(); active = false }
    func selectFormat(_ value: Int) {
        guard !busy else { return }
        format = value
        page = 0
        rebuild()
    }
    func selectPage(_ value: Int) {
        guard !busy, pages.indices.contains(value) else { return }
        page = value
        loadImages()
    }
    private func rebuild() {
        pages = source.pages(withPhotos: format != 0, background: format == 2) { text in
            let height = (text as NSString).boundingRect(with: CGSize(width: 816, height: CGFloat.greatestFiniteMagnitude),
                options: [.usesLineFragmentOrigin, .usesFontLeading],
                attributes: [.font: CoffeePeekNativeStyle.fixedFont(36)], context: nil).height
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
        guard pages.indices.contains(page), source.current().active else { return }
        let token = generation
        let urls = Array(Set(pages[page].photos + [source.avatar].compactMap { $0 }))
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
    func retry() { message = nil; loadImages() }
    var ready: Bool {
        source.current().active && pages.indices.contains(page) && pages[page].photos.allSatisfy { images[$0] != nil }
    }
    var canvas: CommunityStoryCanvas {
        let selected = pages.indices.contains(page) ? pages[page] : nil
        return CommunityStoryCanvas(data: CommunityStoryCardData(source: source), note: selected?.note ?? "",
            photoUrls: selected?.photos ?? [], images: images, dark: dark, photoBackground: format == 2,
            pageLabel: pages.count > 1 ? "\(page + 1) / \(pages.count)" : "")
    }
}
