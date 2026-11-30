import SwiftUI

/// Shared flat-front pouch silhouette for the illustration, camera and found-object reveal.
struct ShelfNativePackOutline: Shape {
    func path(in rect: CGRect) -> Path {
        path { x, y in CGPoint(x: rect.minX + x * rect.width / 92, y: rect.minY + y * rect.height / 132) }
    }

    func path(mappedBy point: (CGFloat, CGFloat) -> CGPoint) -> Path {
        var path = Path()
        path.move(to: point(12, 5))
        path.addCurve(to: point(5, 15), control1: point(7, 5), control2: point(5, 8))
        path.addCurve(to: point(4, 115), control1: point(4, 42), control2: point(3, 80))
        path.addQuadCurve(to: point(10, 126), control: point(4, 125))
        path.addQuadCurve(to: point(82, 126), control: point(46, 127))
        path.addQuadCurve(to: point(89, 118), control: point(89, 126))
        path.addCurve(to: point(87, 15), control1: point(89, 82), control2: point(88, 44))
        path.addQuadCurve(to: point(79, 5), control: point(87, 6))
        path.addQuadCurve(to: point(12, 5), control: point(46, 4))
        path.closeSubpath()
        return path
    }

    static func framingRect(in size: CGSize, stroke: CGFloat = 3) -> CGRect? {
        let unit = min((size.width - stroke) / 100, (size.height - stroke) / 132)
        guard unit > 0 else { return nil }
        return CGRect(x: (size.width - 100 * unit) / 2, y: (size.height - 132 * unit) / 2,
            width: 100 * unit, height: 132 * unit)
    }

    static func folds(in rect: CGRect) -> Path {
        folds { x, y in CGPoint(x: rect.minX + x * rect.width / 92, y: rect.minY + y * rect.height / 132) }
    }

    static func folds(mappedBy point: (CGFloat, CGFloat) -> CGPoint) -> Path {
        var path = Path()
        path.move(to: point(6, 24))
        path.addLine(to: point(87, 24))
        path.move(to: point(5, 118))
        path.addLine(to: point(88, 118))
        return path
    }
}
