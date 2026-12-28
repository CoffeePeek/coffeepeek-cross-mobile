import SwiftUI
import UIKit

struct CoffeePeekCheckInPhotoStrip: View {
    let photos: [CoffeePeekCheckInPhoto]
    let loadImage: CoffeePeekCardImageLoader
    let openPhoto: (Int) -> Void
    var horizontalInset: CGFloat = 16
    @State private var ratios: [String: CGFloat] = [:]
    @State private var availableWidth: CGFloat = 0

    private var contentWidth: CGFloat { max(0, availableWidth - horizontalInset * 2) }
    private var maximumHeight: CGFloat { min(contentWidth * 0.72, 260) }
    private var stripHeight: CGFloat {
        guard photos.count == 1, let photo = photos.first else { return maximumHeight }
        return dimensions(photo, single: true).height
    }

    var body: some View {
        GeometryReader { geometry in
            Group {
                if photos.count == 1, let photo = photos.first {
                    tile(photo, index: 0, single: true).padding(.horizontal, horizontalInset)
                } else {
                    ScrollView(.horizontal) {
                        HStack(alignment: .top, spacing: 8) {
                            ForEach(Array(photos.enumerated()), id: \.element.id) { index, photo in
                                tile(photo, index: index, single: false)
                            }
                        }.padding(.horizontal, horizontalInset)
                    }.scrollIndicators(.hidden)
                }
            }
            .onAppear { availableWidth = geometry.size.width }
            .onChange(of: geometry.size.width) { _, width in availableWidth = width }
        }
        .frame(height: stripHeight)
        .onChange(of: photos.map(\.id)) { _, _ in ratios = [:] }
    }

    private func dimensions(_ photo: CoffeePeekCheckInPhoto, single: Bool) -> CGSize {
        let ratio = max(0.75, photoRatio(photo) ?? 0.75)
        let width = min(contentWidth * (single ? 1 : 0.88), maximumHeight * ratio)
        return CGSize(width: width, height: width / ratio)
    }

    private func photoRatio(_ photo: CoffeePeekCheckInPhoto) -> CGFloat? {
        if let decoded = ratios[photo.id] { return decoded }
        guard let ratio = photo.aspectRatio, ratio.isFinite, ratio > 0 else { return nil }
        return CGFloat(min(16, ratio))
    }

    private func tile(_ photo: CoffeePeekCheckInPhoto, index: Int, single: Bool) -> some View {
        let size = dimensions(photo, single: single)
        return Button { openPhoto(index) } label: {
            CoffeePeekCardImage(url: photo.preview, detail: photo.detail, symbol: nil,
                fits: (photoRatio(photo) ?? 1) >= 0.75, loadImage: loadImage) { decoded in
                    guard photoRatio(photo) == nil, decoded.width > 0, decoded.height > 0 else { return }
                    ratios[photo.id] = min(16, decoded.width / decoded.height)
                }
                .frame(width: size.width, height: size.height)
                .clipShape(RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusPhoto))
        }
        .buttonStyle(.plain).disabled(!photo.canOpen).accessibilityLabel(photo.label)
    }
}

/// A photo that was not ready at once fades in over a quiet tone; the brand is only for a missing or failed photo.
struct CoffeePeekCardImage: View {
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    let url: String?
    var detail: String?
    let symbol: String?
    var fits = false
    var imageAlignment: Alignment = .center
    let loadImage: CoffeePeekCardImageLoader
    var decoded: (CGSize) -> Void = { _ in }
    @State private var image: UIImage?
    @State private var previewImage: UIImage?
    @State private var previewRequest: CoffeePeekCardImageRequest?
    @State private var detailRequest: CoffeePeekCardImageRequest?
    @State private var requestID: UUID?
    @State private var detailRequestID: UUID?
    @State private var hasShownPreview = false
    @State private var hasShownDetail = false
    @State private var usesDetailFallback = false
    @State private var visible = false
    @State private var failed = false
    @State private var requestedAt = Date.distantPast

    private var missing: Bool {
        [url, detail].allSatisfy { ($0 ?? "").trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
    }

    var body: some View {
        GeometryReader { geometry in
            Group {
                if let image {
                    Image(uiImage: image).resizable().aspectRatio(contentMode: fits ? .fit : .fill)
                        .frame(width: geometry.size.width, height: geometry.size.height, alignment: imageAlignment)
                } else if let symbol {
                    CoffeePeekNativeStyle.surface.overlay {
                        Image(systemName: symbol).foregroundStyle(CoffeePeekNativeStyle.secondary)
                    }
                } else if failed || missing {
                    CoffeePeekPhotoPlaceholder()
                } else {
                    CoffeePeekNativeStyle.surfaceVariant
                }
            }.clipped()
        }
        .accessibilityHidden(true)
        .onAppear {
            visible = true
            load()
        }
        .onChange(of: [url, detail]) { _, _ in load() }
        .onChange(of: scenePhase == .background) { _, _ in load() }
        .onDisappear {
            visible = false
            cancel()
        }
    }

    private func load() {
        cancel()
        guard visible, scenePhase != .background else { return }
        let source = url?.trimmingCharacters(in: .whitespacesAndNewlines)
        let target = source?.isEmpty == false ? source : detail
        guard let target, !target.isEmpty else { return }
        let id = UUID()
        requestID = id
        requestedAt = Date()
        let handle = loadImage(target) { next in
            receivePreview(next, id: id, target: target)
        }
        if usesDetailFallback { handle?.cancel() } else { previewRequest = handle }
    }

    private func receivePreview(_ next: UIImage?, id: UUID, target: String) {
        guard requestID == id, !usesDetailFallback else { return }
        previewImage = next
        if next != nil && detailRequest != nil {
            // A renewed preview must not replace the sharper photo or restart its loading.
            if !hasShownDetail { image = next }
            return
        }
        show(next)
        cancelDetail()
        if let next {
            hasShownPreview = true
            decoded(next.size)
        } else if hasShownPreview {
            return
        }
        guard let detail, !detail.isEmpty, detail != target else {
            failed = next == nil
            return
        }
        if next == nil {
            usesDetailFallback = true
            previewRequest?.cancel()
            previewRequest = nil
        }
        upgrade(detail, id: id)
    }

    /// Only the first picture fades, and only when it took a noticeable time: a cached one is shown at once.
    private func show(_ next: UIImage?) {
        let fades = image == nil && next != nil && !reduceMotion && Date().timeIntervalSince(requestedAt) > 0.08
        withAnimation(fades ? .easeOut(duration: 0.22) : nil) { image = next }
        if next != nil { failed = false }
    }

    private func upgrade(_ url: String, id: UUID) {
        let detailID = UUID()
        detailRequestID = detailID
        detailRequest = loadImage(url) { next in
            guard requestID == id, detailRequestID == detailID else { return }
            if let next {
                hasShownDetail = true
                show(next)
                decoded(next.size)
            } else {
                image = hasShownDetail ? nil : previewImage
                failed = image == nil
                // The next preview renewal starts the sharper photo again; without a preview it renews itself.
                if !usesDetailFallback { cancelDetail() }
            }
        }
    }

    private func cancelDetail() {
        detailRequestID = nil
        detailRequest?.cancel()
        detailRequest = nil
        hasShownDetail = false
    }

    private func cancel() {
        requestID = nil
        previewRequest?.cancel()
        cancelDetail()
        previewRequest = nil
        image = nil
        previewImage = nil
        failed = false
        hasShownPreview = false
        usesDetailFallback = false
    }
}

#Preview("Photo strip light") {
    CoffeePeekCheckInPhotoStrip(photos: [0, 1, 2].map {
        CoffeePeekCheckInPhoto(id: "fixture-\($0)", preview: nil, detail: nil, label: "Photo \($0 + 1)")
    }, loadImage: { _, _ in nil }, openPhoto: { _ in }).preferredColorScheme(.light)
}

#Preview("Photo strip dark") {
    CoffeePeekCheckInPhotoStrip(photos: [CoffeePeekCheckInPhoto(id: "fixture", preview: nil, detail: nil, label: "Photo")],
        loadImage: { _, _ in nil }, openPhoto: { _ in }).preferredColorScheme(.dark)
}

@MainActor
private func photoLoadingGeometryPreview() -> some View {
    VStack(alignment: .leading, spacing: 12) {
        ForEach(Array([0.75, 16.0 / 9.0, 0].enumerated()), id: \.offset) { index, ratio in
            let photo = CoffeePeekCheckInPhoto(id: "loading-\(index)", preview: nil, detail: nil,
                label: "Photo", aspectRatio: ratio > 0 ? ratio : nil)
            CoffeePeekCheckInPhotoStrip(photos: [photo], loadImage: { _, _ in nil }, openPhoto: { _ in })
        }
    }.frame(maxWidth: 300)
}
#Preview("Loading photo shapes light") { photoLoadingGeometryPreview().preferredColorScheme(.light) }
#Preview("Loading photo shapes dark") { photoLoadingGeometryPreview().preferredColorScheme(.dark) }

@MainActor
private func cardImageAlignmentPreview() -> some View {
    HStack(alignment: .bottom, spacing: 16) {
        ForEach(0..<2) { index in
            CoffeePeekCardImage(url: "preview-bag", symbol: nil, fits: true,
                imageAlignment: index == 0 ? .center : .bottom, loadImage: { _, receive in
                    receive(UIImage(systemName: "bag.fill")?.withTintColor(.systemYellow, renderingMode: .alwaysOriginal))
                    return nil
                })
                .frame(width: 100, height: 180)
                .background(CoffeePeekNativeStyle.surfaceVariant)
                .overlay(alignment: .bottom) { Rectangle().fill(CoffeePeekNativeStyle.accent).frame(height: 2) }
        }
    }.padding().background(CoffeePeekNativeStyle.background)
}

#Preview("Image alignment light") { cardImageAlignmentPreview().preferredColorScheme(.light) }
#Preview("Image alignment dark") { cardImageAlignmentPreview().preferredColorScheme(.dark) }
