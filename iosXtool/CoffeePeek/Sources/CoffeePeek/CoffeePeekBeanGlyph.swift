// Generated from CoffeePeek coffee-bean.svg.
import SwiftUI

struct CoffeePeekBeanGlyph: Shape {
    func path(in rect: CGRect) -> Path {
        let scale = min(rect.width, rect.height) / 24
        func point(_ x: CGFloat, _ y: CGFloat) -> CGPoint {
            CGPoint(x: rect.midX + (x - 12) * scale, y: rect.midY + (y - 12) * scale)
        }
        var path = Path()
        path.move(to: point(18.7000, 4.5000))
        path.addCurve(to: point(16.7900, 16.0500), control1: point(21.5400, 7.2000), control2: point(20.7100, 12.3000))
        path.addCurve(to: point(4.8100, 17.9300), control1: point(12.8800, 19.7900), control2: point(7.6200, 20.6400))
        path.addCurve(to: point(6.7200, 6.3800), control1: point(1.9700, 15.2300), control2: point(2.8000, 10.1300))
        path.addCurve(to: point(18.7000, 4.5000), control1: point(10.6300, 2.6400), control2: point(15.8900, 1.7900))
        path.closeSubpath()
        path.move(to: point(16.9100, 3.4500))
        path.addCurve(to: point(12.1400, 11.2100), control1: point(17.4400, 6.5000), control2: point(16.2600, 9.3000))
        path.addCurve(to: point(6.8000, 19.0200), control1: point(7.6600, 13.2800), control2: point(6.7400, 16.0600))
        return path
    }
}
