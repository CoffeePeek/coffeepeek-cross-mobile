import SwiftUI
import UIKit

struct CoffeePeekPageControl: UIViewRepresentable {
    let count: Int
    @Binding var selected: Int
    let label: String
    var enabled: Bool = true

    func makeUIView(context: Context) -> UIPageControl {
        let control = UIPageControl()
        control.currentPageIndicatorTintColor = UIColor(CoffeePeekNativeStyle.accent)
        control.pageIndicatorTintColor = UIColor(CoffeePeekNativeStyle.secondary.opacity(0.25))
        control.addTarget(context.coordinator, action: #selector(Coordinator.changed(_:)), for: .valueChanged)
        return control
    }

    func updateUIView(_ control: UIPageControl, context: Context) {
        context.coordinator.selection = $selected
        control.isUserInteractionEnabled = enabled
        control.numberOfPages = count
        control.currentPage = selected
        control.accessibilityLabel = label
    }

    func sizeThatFits(_ proposal: ProposedViewSize, uiView: UIPageControl, context: Context) -> CGSize? {
        CGSize(width: uiView.size(forNumberOfPages: count).width, height: 44)
    }

    func makeCoordinator() -> Coordinator { Coordinator(selection: $selected) }

    @MainActor
    final class Coordinator: NSObject {
        var selection: Binding<Int>
        init(selection: Binding<Int>) { self.selection = selection }
        @objc func changed(_ control: UIPageControl) { selection.wrappedValue = control.currentPage }
    }
}


#Preview("Carousel indicator light") {
    CoffeePeekPageControl(count: 4, selected: .constant(1), label: "Светлая с узором")
        .frame(height: 44).preferredColorScheme(.light)
}
#Preview("Carousel indicator dark") {
    CoffeePeekPageControl(count: 4, selected: .constant(3), label: "Цёмная з узорам")
        .frame(height: 44).preferredColorScheme(.dark)
}
