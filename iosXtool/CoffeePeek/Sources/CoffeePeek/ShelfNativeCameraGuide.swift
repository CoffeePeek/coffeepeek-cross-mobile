import SwiftUI

/// Static framing guidance; camera focus and capture remain owned by the viewfinder.
struct ShelfNativeCameraGuide: View {
    var body: some View {
        Canvas { context, size in
            guard let rect = ShelfNativePackOutline.framingRect(in: size) else { return }
            let style = StrokeStyle(lineWidth: 3, lineCap: .round, lineJoin: .round, dash: [14, 10])
            context.stroke(ShelfNativePackOutline().path(in: rect), with: .color(CoffeePeekNativeStyle.accent), style: style)
            context.stroke(ShelfNativePackOutline.folds(in: rect), with: .color(CoffeePeekNativeStyle.accent), style: style)
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

#Preview("Shelf camera guide light") {
    ShelfNativeCameraGuide().frame(width: 360, height: 540).background(.black).preferredColorScheme(.light)
}
#Preview("Shelf camera guide dark") {
    ShelfNativeCameraGuide().frame(width: 360, height: 540).background(.black).preferredColorScheme(.dark)
}

#Preview("Shelf camera guide compact light") {
    ShelfNativeCameraGuide().frame(width: 252, height: 276).background(.black).preferredColorScheme(.light)
}
#Preview("Shelf camera guide compact dark") {
    ShelfNativeCameraGuide().frame(width: 252, height: 276).background(.black).preferredColorScheme(.dark)
}
