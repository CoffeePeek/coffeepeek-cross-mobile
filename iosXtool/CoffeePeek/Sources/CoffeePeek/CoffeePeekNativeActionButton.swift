import SwiftUI

struct CoffeePeekNativeActionButton: View {
    let title: String
    var primary = true
    var symbol: String? = nil
    var busy = false
    var enabled = true
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) {
                if let symbol { Image(systemName: symbol) }
                if busy { CoffeePeekNativeLoader(color: primary ? CoffeePeekNativeStyle.onAccent : CoffeePeekNativeStyle.foreground, size: 24) }
                Text(title).font(CoffeePeekNativeStyle.font(.headline))
            }
            .multilineTextAlignment(.center)
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
            .frame(maxWidth: .infinity, minHeight: CoffeePeekTokens.control)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .foregroundStyle(primary ? CoffeePeekNativeStyle.onAccent : CoffeePeekNativeStyle.foreground)
        .background(primary ? CoffeePeekNativeStyle.accent : CoffeePeekNativeStyle.surface, in: Capsule())
        .opacity(enabled ? 1 : 0.5)
        .disabled(!enabled || busy)
    }
}

#Preview("Native actions light") {
    VStack {
        CoffeePeekNativeActionButton(title: "CoffeePeek", symbol: "plus", action: {})
        CoffeePeekNativeActionButton(title: "CoffeePeek", primary: false, action: {})
        CoffeePeekNativeActionButton(title: "CoffeePeek", action: {})
    }.padding().preferredColorScheme(.light)
}

#Preview("Native actions dark") {
    VStack {
        CoffeePeekNativeActionButton(title: "CoffeePeek", symbol: "plus", action: {})
        CoffeePeekNativeActionButton(title: "CoffeePeek", primary: false, action: {})
        CoffeePeekNativeActionButton(title: "CoffeePeek", action: {})
    }.padding().preferredColorScheme(.dark)
}
