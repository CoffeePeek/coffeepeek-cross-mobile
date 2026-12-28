import SwiftUI
import UIKit

/// Four normalized corners over the upright source image; processing remains in the feature session.
struct ShelfNativeCropEditor: View {
    let image: UIImage?
    let points: [CGPoint]
    let valid: Bool
    let strings: ShelfNativeStrings
    let move: (Int, Double, Double) -> Void
    let apply: () -> Void
    let cancel: () -> Void
    @State private var selected = 0
    @State private var zoom: CGFloat = 1
    @State private var lastZoom: CGFloat = 1
    @State private var pan = CGSize.zero
    @State private var panStart = CGSize.zero
    @State private var draggingCorner = false

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            Text(strings["shelf_crop_title"]).font(CoffeePeekNativeStyle.font(.title3))
            Text(strings["shelf_crop_hint"]).foregroundStyle(CoffeePeekNativeStyle.secondary)
            canvas.frame(maxWidth: .infinity, maxHeight: .infinity)
            DisclosureGroup(strings["shelf_crop_corner"]) { adjustment }
            if !valid { Text(strings["shelf_crop_invalid"]).foregroundStyle(CoffeePeekNativeStyle.error) }
            CoffeePeekNativeActionButton(title: strings["shelf_crop_apply"], enabled: valid && image != nil, action: apply)
            CoffeePeekNativeActionButton(title: strings["shelf_cancel"], primary: false, action: cancel)
        }
    }

    private var canvas: some View {
        GeometryReader { geometry in
            let bounds = imageBounds(in: geometry.size)
            ZStack {
                CoffeePeekNativeStyle.surfaceVariant
                if let image {
                    Image(uiImage: image).resizable().scaledToFit()
                        .frame(width: bounds.width, height: bounds.height)
                        .position(x: bounds.midX, y: bounds.midY).accessibilityHidden(true)
                }
                shade(in: bounds).fill(.black.opacity(0.35), style: FillStyle(eoFill: true)).allowsHitTesting(false)
                outline(in: bounds).stroke(valid ? CoffeePeekNativeStyle.accent : CoffeePeekNativeStyle.error, lineWidth: 2)
                    .allowsHitTesting(false)
                ForEach(Array(points.indices), id: \.self) { index in handle(index, in: bounds) }
            }
            .coordinateSpace(name: "shelf-crop-image")
            .onAppear { focusSelection(in: geometry.size) }
        }
        .clipped()
        .onTapGesture(count: 2) { zoom = 1; lastZoom = 1; pan = .zero; panStart = .zero }
        .gesture(MagnificationGesture().onChanged { value in zoom = min(6, max(1, lastZoom * value)) }
            .onEnded { _ in lastZoom = zoom })
        .simultaneousGesture(DragGesture(minimumDistance: 12).onChanged { value in
            if !draggingCorner { pan = CGSize(width: panStart.width + value.translation.width, height: panStart.height + value.translation.height) }
        }.onEnded { _ in panStart = pan })
        .background(CoffeePeekNativeStyle.surfaceVariant, in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusBlock))
    }

    private func focusSelection(in size: CGSize) {
        guard points.count == 4 else { return }
        let base = imageBounds(in: size)
        let xs = points.map(\.x), ys = points.map(\.y)
        let left = xs.min() ?? 0, right = xs.max() ?? 1
        let top = ys.min() ?? 0, bottom = ys.max() ?? 1
        zoom = min(3, max(1, min(size.width * 0.78 / max(1, base.width * (right - left)),
            size.height * 0.78 / max(1, base.height * (bottom - top)))))
        let center = CGPoint(x: base.minX + base.width * (left + right) / 2, y: base.minY + base.height * (top + bottom) / 2)
        pan = CGSize(width: (size.width / 2 - center.x) * zoom, height: (size.height / 2 - center.y) * zoom)
        lastZoom = zoom
        panStart = pan
    }

    private func imageBounds(in size: CGSize) -> CGRect {
        let source = image?.size ?? CGSize(width: 3, height: 4)
        let available = CGSize(width: max(1, size.width - 44), height: max(1, size.height - 44))
        let scale = min(available.width / max(1, source.width), available.height / max(1, source.height))
        let fitted = CGSize(width: source.width * scale * zoom, height: source.height * scale * zoom)
        return CGRect(x: (size.width - fitted.width) / 2 + pan.width, y: (size.height - fitted.height) / 2 + pan.height, width: fitted.width, height: fitted.height)
    }

    private func outline(in bounds: CGRect) -> Path {
        Path { path in
            guard let first = points.first else { return }
            path.move(to: position(first, in: bounds))
            for point in points.dropFirst() { path.addLine(to: position(point, in: bounds)) }
            path.closeSubpath()
        }
    }

    private func shade(in bounds: CGRect) -> Path {
        var path = Path(bounds)
        path.addPath(outline(in: bounds))
        return path
    }

    private func position(_ point: CGPoint, in bounds: CGRect) -> CGPoint {
        CGPoint(x: bounds.minX + point.x * bounds.width, y: bounds.minY + point.y * bounds.height)
    }

    private func handle(_ index: Int, in bounds: CGRect) -> some View {
        Circle().fill(selected == index ? CoffeePeekNativeStyle.accent : CoffeePeekNativeStyle.surface)
            .frame(width: 20, height: 20).overlay(Circle().stroke(.black.opacity(0.6), lineWidth: 2))
            .frame(width: 44, height: 44).contentShape(Rectangle())
            .onTapGesture { selected = index }
            .gesture(DragGesture(minimumDistance: 0, coordinateSpace: .named("shelf-crop-image")).onChanged { value in
                selected = index
                draggingCorner = true
                move(index, normalized(value.location.x, start: bounds.minX, length: bounds.width),
                     normalized(value.location.y, start: bounds.minY, length: bounds.height))
            }.onEnded { _ in draggingCorner = false })
            .position(position(points[index], in: bounds))
            .accessibilityLabel(cornerName(index))
            .accessibilityHint(strings["shelf_crop_accessibility_hint"])
            .accessibilityAddTraits(.isButton)
            .accessibilityAction { selected = index }
    }

    private func normalized(_ value: CGFloat, start: CGFloat, length: CGFloat) -> Double {
        Double(min(1, max(0, (value - start) / max(1, length))))
    }

    private func cornerName(_ index: Int) -> String { strings["shelf_crop_corner_\(index + 1)"] }

    private var adjustment: some View {
        VStack(alignment: .leading, spacing: 10) {
            Picker(strings["shelf_crop_corner"], selection: $selected) {
                ForEach(Array(points.indices), id: \.self) { Text(cornerName($0)).tag($0) }
            }.pickerStyle(.menu)
            axis("shelf_crop_horizontal", horizontal: true)
            axis("shelf_crop_vertical", horizontal: false)
        }
    }

    private func axis(_ key: String, horizontal: Bool) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(strings[key]).font(CoffeePeekNativeStyle.font(.caption)).foregroundStyle(CoffeePeekNativeStyle.secondary)
            Slider(value: Binding(get: {
                guard points.indices.contains(selected) else { return 0.5 }
                return Double(horizontal ? points[selected].x : points[selected].y)
            }, set: { value in
                guard points.indices.contains(selected) else { return }
                let point = points[selected]
                move(selected, horizontal ? value : Double(point.x), horizontal ? Double(point.y) : value)
            }), in: 0...1, step: 0.005).accessibilityLabel(strings[key])
        }
    }
}

@MainActor private func shelfCropPreview() -> some View {
    ScrollView {
        ShelfNativeCropEditor(image: UIImage(systemName: "shippingbox.fill"),
            points: [CGPoint(x: 0.15, y: 0.12), CGPoint(x: 0.85, y: 0.15), CGPoint(x: 0.9, y: 0.88), CGPoint(x: 0.1, y: 0.9)],
            valid: true, strings: ShelfNativeStrings("ru"), move: { _, _, _ in }, apply: {}, cancel: {}).padding()
    }.background(CoffeePeekNativeStyle.background).foregroundStyle(CoffeePeekNativeStyle.foreground)
}
#Preview("Crop light") { shelfCropPreview().preferredColorScheme(.light) }
#Preview("Crop dark") { shelfCropPreview().preferredColorScheme(.dark) }
