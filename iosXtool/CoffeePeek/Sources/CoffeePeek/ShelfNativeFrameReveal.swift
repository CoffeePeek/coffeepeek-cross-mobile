import SwiftUI

/// Found-front reveal with continuous dash phase while processing, anchored to the photographed pack.
struct ShelfNativeFrameReveal: View {
    var frame: [CGPoint]
    @Environment(\.accessibilityReduceMotion) private var reducedMotion
    @State private var progress: CGFloat = 0

    var body: some View {
        TimelineView(.animation(minimumInterval: 1.0 / 30, paused: reducedMotion)) { timeline in
            let phase = reducedMotion ? 0 : CGFloat(timeline.date.timeIntervalSinceReferenceDate.truncatingRemainder(dividingBy: 1.2) / 1.2 * 24)
            ShelfNativeFrameContour(frame: frame, progress: reducedMotion ? 1 : progress, phase: phase)
        }
            .onAppear {
                withAnimation(reducedMotion ? nil : .timingCurve(0.4, 0, 0.2, 1, duration: 0.35)) { progress = 1 }
            }
    }
}

// Interpolation mutates only this value's geometry; View.body keeps its MainActor requirement.
private nonisolated struct ShelfNativeFrameContour: View, Animatable {
    var frame: [CGPoint]
    var progress: CGFloat
    var phase: CGFloat = 0
    var animatableData: CGFloat {
        get { progress }
        set { progress = newValue }
    }

    @MainActor var body: some View {
        let color = CoffeePeekNativeStyle.accent
        return Canvas { context, size in
            guard frame.count == 4, frame.allSatisfy({ $0.x.isFinite && $0.y.isFinite }) else { return }
            let point = { (x: CGFloat, y: CGFloat) in mappedPoint(x, y, size: size) }
            let outline = ShelfNativePackOutline().path(mappedBy: point)
            var outside = Path(CGRect(origin: .zero, size: size))
            outside.addPath(outline)
            context.fill(outside, with: .color(.black.opacity(0.45 * Double(progress))), style: FillStyle(eoFill: true))
            let stroke = StrokeStyle(lineWidth: 3, lineCap: .round, lineJoin: .round, dash: [14, 10], dashPhase: phase)
            let drawn = min(1, max(0, progress / 0.75))
            context.stroke(outline.trimmedPath(from: 0, to: drawn), with: .color(color), style: stroke)
            let folds = min(1, max(0, (progress - 0.75) / 0.25))
            context.stroke(ShelfNativePackOutline.folds(mappedBy: point), with: .color(color.opacity(Double(folds))), style: stroke)
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }

    private func mappedPoint(_ x: CGFloat, _ y: CGFloat, size: CGSize) -> CGPoint {
        let u = x / 92
        let v = y / 132
        let top = CGPoint(x: frame[0].x * (1 - u) + frame[1].x * u, y: frame[0].y * (1 - u) + frame[1].y * u)
        let bottom = CGPoint(x: frame[3].x * (1 - u) + frame[2].x * u, y: frame[3].y * (1 - u) + frame[2].y * u)
        return CGPoint(x: (top.x * (1 - v) + bottom.x * v) * size.width,
            y: (top.y * (1 - v) + bottom.y * v) * size.height)
    }
}

private let shelfRevealPreviewFrame = [CGPoint(x: 0.22, y: 0.12), CGPoint(x: 0.83, y: 0.18),
    CGPoint(x: 0.86, y: 0.87), CGPoint(x: 0.14, y: 0.82)]

#Preview("Shelf found pouch light") {
    ShelfNativeFrameContour(frame: shelfRevealPreviewFrame, progress: 1).frame(width: 280, height: 400)
        .background(Color.gray).preferredColorScheme(.light)
}
#Preview("Shelf found pouch dark") {
    ShelfNativeFrameContour(frame: shelfRevealPreviewFrame, progress: 1).frame(width: 280, height: 400)
        .background(Color.gray).preferredColorScheme(.dark)
}
#Preview("Shelf pouch reveal drawing light") {
    ShelfNativeFrameContour(frame: shelfRevealPreviewFrame, progress: 0.6).frame(width: 280, height: 400)
        .background(Color.gray).preferredColorScheme(.light)
}
#Preview("Shelf pouch reveal drawing dark") {
    ShelfNativeFrameContour(frame: shelfRevealPreviewFrame, progress: 0.6).frame(width: 280, height: 400)
        .background(Color.gray).preferredColorScheme(.dark)
}
