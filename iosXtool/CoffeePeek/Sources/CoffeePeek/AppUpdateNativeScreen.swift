import ComposeApp
import SwiftUI

struct AppUpdateNativeHost: View {
    let source: IosAppUpdate
    @StateObject private var model: AppUpdateNativeModel

    init(source: IosAppUpdate) {
        self.source = source
        _model = StateObject(wrappedValue: AppUpdateNativeModel(source))
    }

    var body: some View {
        AppUpdateNativeScreen(error: model.error, strings: model.strings, update: source.openStore)
            .onAppear(perform: model.start).onDisappear(perform: model.stop)
    }
}

@MainActor
private final class AppUpdateNativeModel: ObservableObject {
    @Published var error: String?
    @Published var strings: OwnProfileStrings
    private let source: IosAppUpdate
    private var observations: [IosRootModalObservation] = []

    init(_ source: IosAppUpdate) {
        self.source = source
        error = source.currentError()
        strings = OwnProfileStrings(languageTag: source.languageTag(), table: "NativeAppUpdate")
    }

    func start() {
        guard observations.isEmpty else { return }
        observations = [source.observeError { [weak self] in self?.error = $0 },
            source.observeLanguage { [weak self] tag in
                self?.strings = OwnProfileStrings(languageTag: tag, table: "NativeAppUpdate")
            }]
    }
    func stop() { observations.forEach { $0.cancel() }; observations = [] }
    isolated deinit { observations.forEach { $0.cancel() } }
}

/// Blocks an unsupported version; an optional update uses `UpdateToastNativeView`.
struct AppUpdateNativeScreen: View {
    let error: String?
    let strings: OwnProfileStrings
    let update: () -> Void

    var body: some View {
        ZStack(alignment: .top) {
            Color.black.opacity(0.3).ignoresSafeArea()
            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    Label(strings["appupdate_title_required"], systemImage: "arrow.down.app")
                        .font(CoffeePeekNativeStyle.font(.title3))
                        .accessibilityAddTraits(.isHeader)
                    Text(strings["appupdate_body_required"])
                        .foregroundStyle(CoffeePeekNativeStyle.secondary)
                    if let error { Text(error).foregroundStyle(CoffeePeekNativeStyle.error) }
                    CoffeePeekNativeActionButton(title: strings[error == nil ? "appupdate_app_store" : "appupdate_retry"], action: update)
                }
                .padding(20).background(CoffeePeekNativeStyle.surface, in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusCard))
                .overlay(RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusCard).strokeBorder(CoffeePeekNativeStyle.border, lineWidth: 1))
                .padding(.horizontal, 16).padding(.top, 24).frame(maxWidth: 560).frame(maxWidth: .infinity)
            }.scrollBounceBehavior(.basedOnSize)
        }
        .font(CoffeePeekNativeStyle.font(.body)).foregroundStyle(CoffeePeekNativeStyle.foreground)
    }
}

#Preview("Required update light") {
    AppUpdateNativeScreen(error: nil, strings: OwnProfileStrings(languageTag: "ru", table: "NativeAppUpdate"), update: {})
        .preferredColorScheme(.light)
}
#Preview("Required update dark") {
    AppUpdateNativeScreen(error: nil, strings: OwnProfileStrings(languageTag: "be", table: "NativeAppUpdate"), update: {})
        .preferredColorScheme(.dark)
}
