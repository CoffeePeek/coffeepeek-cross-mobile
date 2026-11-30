import SwiftUI

/// A drawn explanation of photo processing, never a successful sample scan.
struct ShelfNativeScanExample: View {
    let strings: ShelfNativeStrings

    var body: some View {
        VStack(spacing: 8) {
            Canvas { context, size in ShelfNativeScanArtwork.draw(context, size: size) }
                .frame(height: 164).accessibilityHidden(true)
            HStack(alignment: .top, spacing: 12) {
                Text(strings["shelf_scan_example_before"]).frame(maxWidth: .infinity)
                Text(strings["shelf_scan_example_after"]).frame(maxWidth: .infinity)
            }
            .font(CoffeePeekNativeStyle.font(12, weight: "Medium", relativeTo: .caption))
            .multilineTextAlignment(.center)
            .foregroundStyle(CoffeePeekNativeStyle.foreground)
        }
        .padding(12)
        .background(CoffeePeekNativeStyle.surfaceVariant, in: RoundedRectangle(cornerRadius: 20))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(strings["shelf_scan_example_accessibility"])
    }
}

@MainActor
private enum ShelfNativeScanArtwork {
    private static let outlineInk = CoffeePeekNativeStyle.foreground.opacity(0.24)
    private static let mutedInk = CoffeePeekNativeStyle.foreground.opacity(0.14)
    private static let softFill = CoffeePeekNativeStyle.foreground.opacity(0.025)

    static func draw(_ context: GraphicsContext, size: CGSize) {
        let unit = min(size.width / 300, size.height / 164)
        var scene = context
        scene.translateBy(x: (size.width - 300 * unit) / 2, y: (size.height - 164 * unit) / 2)
        scene.scaleBy(x: unit, y: unit)
        photo(scene)
        pouch(scene, center: CGPoint(x: 75, y: 80), scale: 0.84, angle: -7)
        arrow(scene)
        shelf(scene)
        pouch(scene, center: CGPoint(x: 225, y: 78), scale: 1, angle: 0)
    }

    private static func photo(_ context: GraphicsContext) {
        let frame = Path(roundedRect: CGRect(x: 21, y: 8, width: 108, height: 140), cornerRadius: 14)
        context.fill(frame, with: .color(softFill))
        context.stroke(frame, with: .color(mutedInk), lineWidth: 0.9)
    }

    private static func shelf(_ context: GraphicsContext) {
        var rail = Path()
        rail.move(to: CGPoint(x: 175, y: 138))
        rail.addLine(to: CGPoint(x: 275, y: 138))
        context.stroke(rail, with: .color(outlineInk), style: StrokeStyle(lineWidth: 1.2, lineCap: .round))
    }

    private static func arrow(_ context: GraphicsContext) {
        var path = Path()
        path.move(to: CGPoint(x: 143, y: 78))
        path.addLine(to: CGPoint(x: 167, y: 78))
        path.move(to: CGPoint(x: 161, y: 72))
        path.addLine(to: CGPoint(x: 167, y: 78))
        path.addLine(to: CGPoint(x: 161, y: 84))
        context.stroke(path, with: .color(CoffeePeekNativeStyle.accent), style: StrokeStyle(lineWidth: 2, lineCap: .round, lineJoin: .round))
    }

    private static func pouch(_ context: GraphicsContext, center: CGPoint, scale: CGFloat, angle: Double) {
        var bag = context
        bag.translateBy(x: center.x, y: center.y)
        bag.rotate(by: .degrees(angle))
        bag.scaleBy(x: scale, y: scale)
        bag.translateBy(x: -46, y: -66)
        let outline = ShelfNativePackOutline().path(in: CGRect(x: 0, y: 0, width: 92, height: 132))
        bag.fill(outline, with: .color(CoffeePeekNativeStyle.surface))
        bag.stroke(outline, with: .color(outlineInk), lineWidth: 1.2)
        seams(bag)
        label(bag)
    }

    private static func seams(_ context: GraphicsContext) {
        var seams = Path()
        seams.move(to: CGPoint(x: 11, y: 22))
        seams.addLine(to: CGPoint(x: 82, y: 22))
        seams.move(to: CGPoint(x: 9, y: 120))
        seams.addLine(to: CGPoint(x: 84, y: 120))
        context.stroke(seams, with: .color(mutedInk), style: StrokeStyle(lineWidth: 0.9, lineCap: .round))
        context.stroke(Path(ellipseIn: CGRect(x: 43.5, y: 31.5, width: 5, height: 5)), with: .color(mutedInk), lineWidth: 0.8)
    }

    private static func label(_ context: GraphicsContext) {
        let sticker = Path(roundedRect: CGRect(x: 25, y: 48, width: 42, height: 56), cornerRadius: 4)
        context.fill(sticker, with: .color(softFill))
        context.stroke(sticker, with: .color(mutedInk), lineWidth: 0.9)
        let badge = Path(ellipseIn: CGRect(x: 36, y: 55, width: 20, height: 20))
        context.fill(badge, with: .color(CoffeePeekNativeStyle.accent.opacity(0.14)))
        context.stroke(badge, with: .color(CoffeePeekNativeStyle.accent), lineWidth: 1.2)
        bean(context)
        var rules = Path()
        rules.move(to: CGPoint(x: 35, y: 84))
        rules.addLine(to: CGPoint(x: 57, y: 84))
        rules.move(to: CGPoint(x: 39, y: 91))
        rules.addLine(to: CGPoint(x: 53, y: 91))
        context.stroke(rules, with: .color(mutedInk), style: StrokeStyle(lineWidth: 0.9, lineCap: .round))
    }

    private static func bean(_ context: GraphicsContext) {
        var mark = context
        mark.translateBy(x: 46, y: 65)
        mark.rotate(by: .degrees(28))
        let ink = CoffeePeekNativeStyle.foreground.opacity(0.65)
        mark.stroke(Path(ellipseIn: CGRect(x: -3.5, y: -6, width: 7, height: 12)), with: .color(ink), lineWidth: 0.9)
        var split = Path()
        split.move(to: CGPoint(x: 0.5, y: -4.5))
        split.addCurve(to: CGPoint(x: -0.5, y: 4.5), control1: CGPoint(x: -3, y: -1), control2: CGPoint(x: 3, y: 1))
        mark.stroke(split, with: .color(ink), style: StrokeStyle(lineWidth: 0.9, lineCap: .round))
    }

}

#Preview("Shelf scan example light") {
    ShelfNativeScanExample(strings: ShelfNativeStrings("ru")).padding(16).preferredColorScheme(.light)
}
#Preview("Shelf scan example dark") {
    ShelfNativeScanExample(strings: ShelfNativeStrings("ru")).padding(16).preferredColorScheme(.dark)
}
#Preview("Shelf scan example compact large text") {
    ShelfNativeScanExample(strings: ShelfNativeStrings("be")).padding(16).frame(width: 320)
        .dynamicTypeSize(.accessibility1).preferredColorScheme(.light)
}
