// Generated from the CoffeePeek average check SVG master.
import SwiftUI

struct CoffeePeekAverageCheckGlyph: Shape {
    func path(in rect: CGRect) -> Path {
        let scale = min(rect.width, rect.height) / 24
        func point(_ x: CGFloat, _ y: CGFloat) -> CGPoint {
            CGPoint(x: rect.midX + (x - 12) * scale, y: rect.midY + (y - 12) * scale)
        }
        var path = Path()
        path.move(to: point(6.0000, 4.3500))
        path.addCurve(to: point(7.0800, 3.2700), control1: point(6.0000, 3.7500), control2: point(6.4800, 3.2700))
        path.addLine(to: point(16.9200, 3.2700))
        path.addCurve(to: point(18.0000, 4.3500), control1: point(17.5200, 3.2700), control2: point(18.0000, 3.7500))
        path.addLine(to: point(18.0000, 20.7500))
        path.addLine(to: point(15.0000, 18.9700))
        path.addLine(to: point(12.0000, 20.7500))
        path.addLine(to: point(9.0000, 18.9700))
        path.addLine(to: point(6.0000, 20.7500))
        path.addLine(to: point(6.0000, 4.3500))
        path.closeSubpath()
        path.move(to: point(9.1700, 8.0900))
        path.addLine(to: point(14.8300, 8.0900))
        path.move(to: point(9.1700, 11.8000))
        path.addLine(to: point(14.8300, 11.8000))
        path.move(to: point(11.9600, 15.5100))
        path.addLine(to: point(14.8300, 15.5100))
        return path
    }
}
