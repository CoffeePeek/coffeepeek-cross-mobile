import ComposeApp
import SwiftUI
import UIKit

@MainActor
func makeCheckInDetailController(detail: IosCheckInDetail) -> UIViewController {
    CheckInDetailHostingController(detail: detail)
}

@MainActor
private final class CheckInDetailHostingController: UIHostingController<CheckInDetailNativeHost> {
    private let detail: IosCheckInDetail
    private let visibility: CoffeePeekNativeControllerVisibility
    private var navigationObservation: IosCheckInDetailObservation?
    init(detail: IosCheckInDetail) {
        self.detail = detail
        let visibility = CoffeePeekNativeControllerVisibility { detail.setVisible(visible: $0) }
        self.visibility = visibility
        super.init(rootView: CheckInDetailNativeHost(detail: detail, visibility: visibility))
        navigationObservation = detail.observe { [weak self] state in self?.updateNavigation(state) }
        view.backgroundColor = .clear
    }
    @MainActor required dynamic init?(coder: NSCoder) { return nil }
    override func viewWillAppear(_ animated: Bool) {
        super.viewWillAppear(animated)
        updateNavigation(detail.current())
    }
    override func viewDidAppear(_ animated: Bool) {
        super.viewDidAppear(animated)
        visibility.setShowing(true)
    }
    override func viewWillDisappear(_ animated: Bool) {
        visibility.setShowing(false)
        super.viewWillDisappear(animated)
    }
    private func updateNavigation(_ state: IosCheckInDetailState) {
        title = state.title
        let item = parent?.navigationItem ?? navigationItem
        item.title = state.title
        item.rightBarButtonItem = menuButton(state)
        item.hidesBackButton = !state.dismissAllowed
    }
    private func menuButton(_ state: IosCheckInDetailState) -> UIBarButtonItem? {
        guard state.active, let card = state.card, card.active else { return nil }
        let data = CoffeePeekCheckInCardData(state: card)
        guard !data.menu.isEmpty else { return nil }
        let items = data.menu.map { menuAction($0) }
        let button = UIBarButtonItem(image: UIImage(systemName: "ellipsis"), style: .plain, target: nil, action: nil)
        button.accessibilityLabel = data.menuLabel
        button.menu = UIMenu(children: items)
        return button
    }
    private func menuAction(_ item: CoffeePeekCheckInMenuItem) -> UIAction {
        var attributes: UIMenuElement.Attributes = []
        if item.destructive { attributes.insert(.destructive) }
        if !item.enabled { attributes.insert(.disabled) }
        return UIAction(title: item.label, image: UIImage(systemName: coffeePeekCheckInMenuSymbol(item.id)),
            attributes: attributes) { [weak self] _ in self?.detail.perform(action: item.id) }
    }
    isolated deinit {
        navigationObservation?.cancel()
        detail.close()
    }
}

@MainActor
private struct CheckInDetailNativeHost: View {
    @StateObject private var model: CheckInDetailNativeModel
    let visibility: CoffeePeekNativeControllerVisibility
    @Environment(\.scenePhase) private var scenePhase

    init(detail: IosCheckInDetail, visibility: CoffeePeekNativeControllerVisibility) {
        _model = StateObject(wrappedValue: CheckInDetailNativeModel(detail: detail))
        self.visibility = visibility
    }

    var body: some View {
        CheckInDetailNativeContent(state: model.presentation, loadImage: model.loadImage,
            perform: { model.detail.perform(action: $0) },
            openPhoto: { model.detail.openPhoto(index: Int32($0)) })
            .onAppear {
                model.observe()
                visibility.setForeground(scenePhase == .active)
            }
            .onChange(of: scenePhase) { _, phase in visibility.setForeground(phase == .active) }
            .coffeePeekCommunityOverlays(model.detail.overlays)
            .background(CoffeePeekLocalBackProtection(protected: !model.state.dismissAllowed))
    }
}

@MainActor
private final class CheckInDetailNativeModel: ObservableObject {
    let detail: IosCheckInDetail
    @Published private(set) var state: IosCheckInDetailState
    private var observation: IosCheckInDetailObservation?

    init(detail: IosCheckInDetail) {
        self.detail = detail
        state = detail.current()
    }

    isolated deinit { observation?.cancel() }

    func observe() {
        guard observation == nil else { return }
        state = detail.current()
        observation = detail.observe { [weak self] in self?.state = $0 }
    }

    var loadImage: CoffeePeekCardImageLoader {
        { [detail] url, complete in
            let observation = detail.loadImage(url: url, onImage: complete)
            return CoffeePeekCardImageRequest { observation.cancel() }
        }
    }

    var presentation: CheckInDetailNativePresentation {
        guard state.active else { return CheckInDetailNativePresentation(active: false) }
        var result = CheckInDetailNativePresentation(loadingLabel: state.loadingLabel, errorText: state.errorText,
            retryLabel: state.retryLabel, notice: state.notice, dismissAllowed: state.dismissAllowed)
        if let card = state.card, card.active { result.card = CoffeePeekCheckInCardData(state: card) }
        if let confirmation = state.confirmation {
            result.confirmation = CheckInDetailNativeConfirmation(title: confirmation.title, body: confirmation.body,
                confirmLabel: confirmation.confirmLabel, cancelLabel: confirmation.cancelLabel)
        }
        return result
    }
}

/// The Home route has its own SwiftUI navigation header instead of a UIKit bar.
@MainActor
struct CheckInDetailToolbarMenu: View {
    @StateObject private var model: CheckInDetailNativeModel
    init(detail: IosCheckInDetail) {
        _model = StateObject(wrappedValue: CheckInDetailNativeModel(detail: detail))
    }
    var body: some View {
        Group {
            if let card = model.presentation.card, !card.menu.isEmpty {
                CoffeePeekCheckInMenu(items: card.menu, label: card.menuLabel, cancelLabel: card.cancelLabel,
                    perform: { model.detail.perform(action: $0) }).shopDetailGlassCircle()
            } else { Color.clear.frame(width: 44, height: 44).accessibilityHidden(true) }
        }.onAppear(perform: model.observe)
    }
}
