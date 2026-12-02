import ComposeApp
import SwiftUI
import UIKit

@MainActor
func makeCommunityStoryController(story: IosCommunityStory) -> UIViewController {
    CommunityStoryController(story: story)
}

@MainActor
private final class CommunityStoryController: UIHostingController<CommunityStoryScreen>, UIAdaptivePresentationControllerDelegate {
    private let source: IosCommunityStory
    init(story: IosCommunityStory) {
        source = story
        super.init(rootView: CommunityStoryScreen(source: story))
        modalPresentationStyle = .pageSheet
        sheetPresentationController?.detents = [.large()]
        sheetPresentationController?.prefersGrabberVisible = true
        presentationController?.delegate = self
    }
    @MainActor required dynamic init?(coder: NSCoder) { return nil }
    func presentationControllerDidDismiss(_ presentationController: UIPresentationController) { source.close() }
    isolated deinit { source.close() }
}

struct CommunityStoryScreen: View {
    @Environment(\.dismiss) private var dismiss
    @StateObject private var model: CommunityStoryModel
    init(source: IosCommunityStory) { _model = StateObject(wrappedValue: CommunityStoryModel(source: source)) }

    var body: some View {
        CommunityStorySheetContent(state: state, posters: (0..<4).map { model.canvas(style: $0) }, label: model.label,
            onFormat: model.selectFormat,
            retry: model.retry, dismissMessage: { model.message = nil }, send: { await model.send($0) })
            .background(CoffeePeekNativeStyle.background)
            .foregroundStyle(CoffeePeekNativeStyle.foreground)
            .tint(CoffeePeekNativeStyle.accent)
            .task { model.observe() }
            .task(id: model.message) {
                guard let message = model.message, model.ready else { return }
                try? await Task.sleep(for: .seconds(UIAccessibility.isVoiceOverRunning ? 8 : 4))
                if !Task.isCancelled, model.message == message { model.message = nil }
            }
            .onChange(of: model.active) { _, active in if !active { dismiss() } }
            .accessibilityAction(.escape) { model.close(); dismiss() }
            .sheet(item: $model.activity) { CommunityStoryActivity(items: $0.items) }
    }

    private var state: CommunityStorySheetState {
        CommunityStorySheetState(busy: model.busy, ready: model.ready,
            formats: [0, 1, 2, 3], format: model.format, message: model.message,
            description: [model.source.author, model.source.title, model.source.date,
                model.page?.note ?? "",
                model.source.drink ?? "", model.source.roaster ?? ""].joined(separator: ", "))
    }
}

private struct CommunityStorySheetState {
    let busy: Bool
    let ready: Bool
    let formats: [Int]
    let format: Int
    let message: String?
    let description: String
}

private struct CommunityStorySheetContent: View {
    @ScaledMetric(relativeTo: .body) private var minimumHeight: CGFloat = 620
    let state: CommunityStorySheetState
    let posters: [CommunityStoryCanvas]
    let label: (String) -> String
    let onFormat: (Int) -> Void
    let retry: () -> Void
    let dismissMessage: () -> Void
    let send: @MainActor (CommunityStoryDestination) async -> Void

    var body: some View {
        GeometryReader { geometry in
            ScrollView {
                VStack(spacing: 0) {
                    header
                    preview
                    formatDots
                    delivery.padding(.top, 12)
                }.padding(.horizontal, 20).padding(.bottom, 16)
                    .frame(height: max(geometry.size.height, minimumHeight))
            }
        }.overlay(alignment: .bottom) {
            feedback.padding(.horizontal, 20).padding(.bottom, 100)
        }
    }

    private var header: some View {
        Text(label("title")).font(CoffeePeekNativeStyle.font(22, weight: "Bold", relativeTo: .title2))
            .multilineTextAlignment(.center).frame(maxWidth: .infinity, alignment: .center)
            .padding(.top, 20).padding(.bottom, 16)
    }

    private var preview: some View {
        GeometryReader { geometry in
            let width = min(geometry.size.width * 0.88, geometry.size.height * 9 / 16)
            TabView(selection: Binding(get: { state.format }, set: { if !state.busy { onFormat($0) } })) {
                ForEach(state.formats, id: \.self) { index in
                    posters[index].scaleEffect(width / 1080, anchor: .topLeading)
                        .frame(width: width, height: width * 16 / 9, alignment: .topLeading)
                        .clipShape(RoundedRectangle(cornerRadius: 24))
                        .accessibilityElement(children: .ignore).accessibilityLabel(state.description)
                        .frame(maxWidth: .infinity, maxHeight: .infinity).tag(index)
                }
            }.tabViewStyle(.page(indexDisplayMode: .never)).allowsHitTesting(!state.busy)
        }
    }

    private var formatDots: some View {
        CoffeePeekPageControl(count: state.formats.count,
            selected: Binding(get: { state.format }, set: { if !state.busy { onFormat($0) } }),
            label: formatLabel(state.format), enabled: !state.busy)
            .frame(height: 44).fixedSize(horizontal: true, vertical: false)
    }

    private var delivery: some View {
        HStack(alignment: .top, spacing: 28) {
            deliveryButton("instagram", symbol: "camera") { await send(.instagram) }
            deliveryButton("save", symbol: "photo") { await send(.save) }
            deliveryButton("more", symbol: "ellipsis") { await send(.more) }
        }.frame(maxWidth: .infinity, alignment: .center).disabled(!state.ready || state.busy)
    }

    @ViewBuilder private var feedback: some View {
        if !state.ready {
            VStack(spacing: 8) {
                if let message = state.message {
                    Text(message).font(CoffeePeekNativeStyle.font(14))
                    Button(label("retry"), action: retry).frame(minHeight: 44)
                } else { CoffeePeekNativeLoader(label: label("loading"), size: 24, showsLabel: true) }
            }.padding(16).background(CoffeePeekNativeStyle.surface, in: RoundedRectangle(cornerRadius: 12))
        } else if let message = state.message {
            CoffeePeekNativeMessage(text: message, actionLabel: nil, dismissLabel: label("close"),
                dismiss: dismissMessage, performAction: {})
                .id(message).onAppear { UIAccessibility.post(notification: .announcement, argument: message) }
        }
    }

    private func deliveryButton(_ key: String, symbol: String,
                                action: @escaping @MainActor () async -> Void) -> some View {
        Button { Task { await action() } } label: {
            VStack(alignment: .center, spacing: 8) {
                ZStack {
                    Circle().fill(CoffeePeekNativeStyle.accent)
                    if key == "instagram" { CommunityStoryInstagramMark().scaleEffect(27.0 / 22.0) }
                    else { Image(systemName: symbol).font(.system(size: 27)).accessibilityHidden(true) }
                }.frame(width: 66, height: 66).foregroundStyle(CoffeePeekNativeStyle.onAccent)
                    .opacity(state.ready && !state.busy ? 1 : 0.4)
                Text(label(key)).font(CoffeePeekNativeStyle.font(14, weight: "Medium", relativeTo: .caption))
                    .lineLimit(1).fixedSize(horizontal: true, vertical: false).multilineTextAlignment(.center)
            }.frame(width: 66, alignment: .center)
        }.buttonStyle(.plain).accessibilityLabel(label(key))
    }

    private func formatLabel(_ format: Int) -> String {
        label(["light", "lightPattern", "dark", "darkPattern"][format])
    }
}

private struct CommunityStoryInstagramMark: View {
    var body: some View {
        ZStack {
            RoundedRectangle(cornerRadius: 5).stroke(lineWidth: 2)
            Circle().stroke(lineWidth: 2).frame(width: 10, height: 10)
            Circle().frame(width: 3, height: 3).offset(x: 6, y: -6)
        }.frame(width: 22, height: 22).accessibilityHidden(true)
    }
}

private func storyPreviewLabel(_ key: String) -> String {
    ["title": "Поделиться чекином", "light": "Светлая", "dark": "Тёмная", "instagram": "В сторис",
     "save": "Сохранить", "more": "Ещё", "lightPattern": "Светлая с узором", "darkPattern": "Тёмная с узором",
     "saved": "Изображение сохранено", "close": "Закрыть"][key] ?? key
}

@MainActor private func storySheetPreview(_ dark: Bool, feedback: Bool = false) -> some View {
    let posters = (0..<4).map { style in
        CommunityStoryCanvas(data: .init(author: "Матвей", title: "LoveCoffee", rating: 4.7, drink: "V60 / воронка"),
            note: "Рекомендую однозначно.", photoUrls: [], images: [:], dark: style >= 2, patterned: style % 2 == 1)
    }
    let state = CommunityStorySheetState(busy: false, ready: true, formats: [0, 1, 2, 3],
        format: dark ? 2 : 0, message: feedback ? storyPreviewLabel("saved") : nil, description: "LoveCoffee")
    return CommunityStorySheetContent(state: state, posters: posters, label: storyPreviewLabel,
        onFormat: { _ in }, retry: {}, dismissMessage: {}, send: { _ in })
        .background(CoffeePeekNativeStyle.background).foregroundStyle(CoffeePeekNativeStyle.foreground)
        .preferredColorScheme(dark ? .dark : .light)
}

#Preview("Share sheet light") { storySheetPreview(false) }
#Preview("Share sheet dark") { storySheetPreview(true) }
#Preview("Saved notification light") { storySheetPreview(false, feedback: true) }
#Preview("Saved notification dark") { storySheetPreview(true, feedback: true) }
#Preview("Share sheet narrow large text light") { storySheetPreview(false).frame(width: 320).dynamicTypeSize(.xxxLarge) }
#Preview("Share sheet narrow large text dark") { storySheetPreview(true).frame(width: 320).dynamicTypeSize(.xxxLarge) }
