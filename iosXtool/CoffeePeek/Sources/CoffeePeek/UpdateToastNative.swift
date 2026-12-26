import ComposeApp
import SwiftUI
import UIKit

/// Shows the optional-update toast above the tabs. Only the toast itself takes touches; UIKit modals still cover it.
@MainActor
final class CoffeePeekUpdateToastPresenter {
    private let source: IosNativeRoot
    private weak var host: UIViewController?
    private var observation: IosRootObservation?
    private var controller: UIHostingController<UpdateToastNativeView>?
    private var announced: String?

    init(source: IosNativeRoot, host: UIViewController) {
        self.source = source
        self.host = host
    }
    isolated deinit { observation?.cancel() }
    func start() {
        guard observation == nil else { return }
        observation = source.observeUpdateToast { [weak self] in self?.receive($0) }
    }
    private func receive(_ state: IosUpdateToastState?) {
        guard let state else { hide(); return }
        let view = UpdateToastNativeView(state: state, action: source.performUpdate, close: source.closeUpdateToast)
        if let controller { controller.rootView = view } else { show(view) }
        announce(view.message)
    }
    private func show(_ view: UpdateToastNativeView) {
        guard let host else { return }
        let next = UIHostingController(rootView: view)
        next.sizingOptions = .intrinsicContentSize
        next.safeAreaRegions = []
        next.view.backgroundColor = .clear
        next.view.translatesAutoresizingMaskIntoConstraints = false
        host.addChild(next)
        host.view.addSubview(next.view)
        let guide = host.view.safeAreaLayoutGuide
        let width = next.view.widthAnchor.constraint(equalTo: guide.widthAnchor, constant: -32)
        width.priority = .defaultHigh
        NSLayoutConstraint.activate([
            next.view.topAnchor.constraint(equalTo: guide.topAnchor, constant: 8),
            next.view.centerXAnchor.constraint(equalTo: guide.centerXAnchor),
            next.view.widthAnchor.constraint(lessThanOrEqualToConstant: 560), width
        ])
        next.didMove(toParent: host)
        controller = next
        guard !UIAccessibility.isReduceMotionEnabled else { return }
        next.view.alpha = 0
        UIView.animate(withDuration: 0.22) { next.view.alpha = 1 }
    }
    private func hide() {
        announced = nil
        guard let old = controller else { return }
        controller = nil
        let remove = {
            old.willMove(toParent: nil)
            old.view.removeFromSuperview()
            old.removeFromParent()
        }
        guard !UIAccessibility.isReduceMotionEnabled else { remove(); return }
        UIView.animate(withDuration: 0.22, animations: { old.view.alpha = 0 }, completion: { _ in remove() })
    }
    private func announce(_ message: String) {
        guard announced != message else { return }
        announced = message
        UIAccessibility.post(notification: .announcement, argument: message)
    }
}

struct UpdateToastNativeView: View {
    let state: IosUpdateToastState
    let action: () -> Void
    let close: () -> Void
    private var strings: OwnProfileStrings { OwnProfileStrings(languageTag: state.languageTag, table: "NativeAppUpdate") }
    var message: String { state.message ?? strings[state.titleKey] }

    var body: some View {
        HStack(spacing: 12) {
            leading.frame(width: 24, height: 24).accessibilityHidden(true)
            Text(message).font(CoffeePeekNativeStyle.font(.callout, weight: "Medium"))
                .fixedSize(horizontal: false, vertical: true).frame(maxWidth: .infinity, alignment: .leading)
            if let key = state.actionKey {
                Button(action: action) {
                    Text(strings[key]).font(CoffeePeekNativeStyle.font(.callout, weight: "SemiBold")).lineLimit(1)
                        .foregroundStyle(CoffeePeekNativeStyle.onAccent)
                        .padding(.horizontal, 14).padding(.vertical, 8)
                        .background(CoffeePeekNativeStyle.accent, in: Capsule())
                        .frame(minHeight: 44).contentShape(Rectangle())
                }.buttonStyle(.plain)
            }
            Button(action: close) {
                Image(systemName: "xmark").foregroundStyle(CoffeePeekNativeStyle.secondary)
                    .frame(width: 44, height: 44).contentShape(Rectangle())
            }.buttonStyle(.plain).accessibilityLabel(strings["appupdate_close"])
        }
        .padding(.leading, 16).padding(.trailing, 4).padding(.vertical, 6)
        .foregroundStyle(CoffeePeekNativeStyle.foreground)
        .background(CoffeePeekNativeStyle.surface, in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusBlock))
        .overlay { RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusBlock).strokeBorder(CoffeePeekNativeStyle.border, lineWidth: 1) }
        .accessibilityElement(children: .contain)
        .accessibilityAction(.escape, close)
    }

    @ViewBuilder private var leading: some View {
        if state.busy { CoffeePeekNativeLoader(color: CoffeePeekNativeStyle.secondaryAccent, size: 24) }
        else if state.failed { Image(systemName: "exclamationmark.circle").foregroundStyle(CoffeePeekNativeStyle.error) }
        else if state.succeeded { Image(systemName: "checkmark.circle").foregroundStyle(CoffeePeekNativeStyle.adaptive(0x166534, 0x22C55E)) }
        else { Image(systemName: "sparkles").foregroundStyle(CoffeePeekNativeStyle.secondaryAccent) }
    }
}

@MainActor
private func updateToastPreview(_ languageTag: String) -> some View {
    func toast(_ title: String, message: String? = nil, action: String? = nil, busy: Bool = false,
               succeeded: Bool = false, failed: Bool = false) -> some View {
        UpdateToastNativeView(state: IosUpdateToastState(titleKey: title, message: message, actionKey: action, busy: busy,
            succeeded: succeeded, failed: failed, languageTag: languageTag), action: {}, close: {})
    }
    return VStack(spacing: 12) {
        toast("appupdate_checking", busy: true)
        toast("appupdate_up_to_date", succeeded: true)
        toast("appupdate_title_available", action: "appupdate_app_store")
        toast("appupdate_opening_store", busy: true)
        toast("appupdate_check_failed", action: "appupdate_retry", failed: true)
    }.padding(16).frame(maxHeight: .infinity, alignment: .top).background(CoffeePeekNativeStyle.background)
}

#Preview("Update toast light") { updateToastPreview("en").preferredColorScheme(.light) }
#Preview("Update toast dark") { updateToastPreview("ru").preferredColorScheme(.dark) }
