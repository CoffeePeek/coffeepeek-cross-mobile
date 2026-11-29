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
        CommunityStorySheetContent(state: state, poster: model.canvas, label: model.label,
            onTheme: { model.dark.toggle() }, onFormat: model.selectFormat, onPage: model.selectPage,
            retry: model.retry, send: { await model.send($0) })
            .background(CoffeePeekNativeStyle.background)
            .foregroundStyle(CoffeePeekNativeStyle.foreground)
            .tint(CoffeePeekNativeStyle.accent)
            .task { model.observe() }
            .onChange(of: model.active) { _, active in if !active { dismiss() } }
            .accessibilityAction(.escape) { model.close(); dismiss() }
            .sheet(item: $model.activity) { CommunityStoryActivity(items: $0.items) }
    }

    private var state: CommunityStorySheetState {
        CommunityStorySheetState(dark: model.dark, busy: model.busy, ready: model.ready,
            formats: model.source.photos.isEmpty ? [0] : [1, 0, 2], format: model.format, page: model.page,
            pageCount: model.pages.count, message: model.message,
            description: [model.source.author, model.source.title, model.source.date,
                model.pages.indices.contains(model.page) ? model.pages[model.page].note : "",
                model.source.drink ?? ""].joined(separator: ", "))
    }
}

private struct CommunityStorySheetState {
    let dark: Bool
    let busy: Bool
    let ready: Bool
    let formats: [Int]
    let format: Int
    let page: Int
    let pageCount: Int
    let message: String?
    let description: String
}

private struct CommunityStorySheetContent: View {
    @ScaledMetric(relativeTo: .body) private var minimumHeight: CGFloat = 620
    let state: CommunityStorySheetState
    let poster: CommunityStoryCanvas
    let label: (String) -> String
    let onTheme: () -> Void
    let onFormat: (Int) -> Void
    let onPage: (Int) -> Void
    let retry: () -> Void
    let send: @MainActor (CommunityStoryDestination) async -> Void

    var body: some View {
        GeometryReader { geometry in
            ScrollView {
                VStack(spacing: 0) {
                    header
                    preview
                    formatDots
                    if state.pageCount > 1 { pageControls }
                    if let message = state.message {
                        Text(message).font(.footnote).accessibilityAddTraits(.isStaticText)
                        if !state.ready { Button(label("retry"), action: retry) }
                    }
                    delivery.padding(.top, 12)
                }.padding(.horizontal, 20).padding(.bottom, 16)
                    .frame(height: max(geometry.size.height, minimumHeight))
            }
        }
    }

    private var header: some View {
        HStack {
            Text(label("title")).font(CoffeePeekNativeStyle.font(22, weight: "Bold", relativeTo: .title2))
                .frame(maxWidth: .infinity, alignment: .leading)
            Button(action: onTheme) {
                Image(systemName: state.dark ? "sun.max" : "moon").font(.system(size: 22)).frame(width: 44, height: 44)
            }.buttonStyle(.plain).disabled(state.busy).accessibilityLabel(label(state.dark ? "light" : "dark"))
        }.padding(.top, 20).padding(.bottom, 16)
    }

    private var preview: some View {
        GeometryReader { geometry in
            let width = min(geometry.size.width * 0.88, geometry.size.height * 9 / 16)
            poster.scaleEffect(width / 1080, anchor: .topLeading)
                .frame(width: width, height: width * 16 / 9, alignment: .topLeading).clipped()
                .gesture(DragGesture(minimumDistance: 24).onEnded { value in
                    guard abs(value.translation.width) > width * 0.12 else { return }
                    stepFormat(value.translation.width < 0 ? 1 : -1)
                })
                .accessibilityElement(children: .ignore).accessibilityLabel(state.description)
                .accessibilityAdjustableAction { direction in
                    switch direction {
                    case .increment: stepFormat(1)
                    case .decrement: stepFormat(-1)
                    @unknown default: break
                    }
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
    }

    private var formatDots: some View {
        HStack(spacing: 0) {
            ForEach(state.formats, id: \.self) { format in
                Button { onFormat(format) } label: {
                    Circle().fill(format == state.format ? CoffeePeekNativeStyle.accent : CoffeePeekNativeStyle.secondary.opacity(0.25))
                        .frame(width: 8, height: 8).frame(width: 44, height: 44)
                }.buttonStyle(.plain).disabled(state.busy).accessibilityLabel(formatLabel(format))
                    .accessibilityAddTraits(format == state.format ? .isSelected : [])
            }
        }
    }

    private var pageControls: some View {
        HStack(spacing: 12) {
            Button { onPage(state.page - 1) } label: { Image(systemName: "chevron.left").frame(width: 44, height: 44) }
                .disabled(state.page == 0).accessibilityLabel(label("previous"))
            Text("\(state.page + 1) / \(state.pageCount)").font(CoffeePeekNativeStyle.font(13)).monospacedDigit()
            Button { onPage(state.page + 1) } label: { Image(systemName: "chevron.right").frame(width: 44, height: 44) }
                .disabled(state.page + 1 == state.pageCount).accessibilityLabel(label("next"))
        }.disabled(state.busy)
    }

    private var delivery: some View {
        VStack(spacing: 8) {
            if !state.ready && state.message == nil { Text(label("loading")).font(.footnote) }
            HStack {
                deliveryButton("instagram", symbol: "camera") { await send(.instagram) }
                Spacer()
                deliveryButton("save", symbol: "photo") { await send(.save) }
                Spacer()
                deliveryButton("more", symbol: "ellipsis") { await send(.more) }
            }.disabled(!state.ready || state.busy)
        }
    }

    private func deliveryButton(_ key: String, symbol: String, action: @escaping @MainActor () async -> Void) -> some View {
        Button { Task { await action() } } label: {
            VStack(spacing: 8) {
                ZStack {
                    Circle().fill(CoffeePeekNativeStyle.accent)
                    if key == "instagram" { CommunityStoryInstagramMark() }
                    else { Image(systemName: symbol).font(.system(size: 27)).accessibilityHidden(true) }
                }.frame(width: 60, height: 60).foregroundStyle(CoffeePeekNativeStyle.onAccent)
                    .opacity(state.ready && !state.busy ? 1 : 0.4)
                Text(label(key)).font(CoffeePeekNativeStyle.font(14, weight: "Medium", relativeTo: .caption))
            }
        }.buttonStyle(.plain).accessibilityLabel(label(key))
    }

    private func formatLabel(_ format: Int) -> String { label(format == 0 ? "card" : format == 1 ? "collage" : "photo") }

    private func stepFormat(_ direction: Int) {
        guard !state.busy, let index = state.formats.firstIndex(of: state.format) else { return }
        onFormat(state.formats[min(max(index + direction, 0), state.formats.count - 1)])
    }
}

private struct CommunityStoryInstagramMark: View {
    var body: some View {
        ZStack {
            RoundedRectangle(cornerRadius: 7).stroke(lineWidth: 2.2)
            Circle().stroke(lineWidth: 2.2).frame(width: 12, height: 12)
            Circle().frame(width: 3.5, height: 3.5).offset(x: 8, y: -8)
        }.frame(width: 27, height: 27).accessibilityHidden(true)
    }
}

private func storyPreviewLabel(_ key: String) -> String {
    ["title": "Поделиться чекином", "light": "Светлая", "dark": "Тёмная", "instagram": "В сторис",
     "save": "Сохранить", "more": "Ещё", "card": "Без фото", "collage": "Фото внутри", "photo": "Фото фоном"][key] ?? key
}

@MainActor private func storySheetPreview(_ dark: Bool) -> some View {
    let poster = CommunityStoryCanvas(data: .init(author: "Матвей", title: "LoveCoffee", rating: 4.7, drink: "V60 / воронка"),
        note: "Рекомендую однозначно.", photoUrls: [], images: [:], dark: dark, photoBackground: false, pageLabel: "")
    let state = CommunityStorySheetState(dark: dark, busy: false, ready: true, formats: [1, 0, 2],
        format: 1, page: 0, pageCount: 1, message: nil, description: "LoveCoffee")
    return CommunityStorySheetContent(state: state, poster: poster, label: storyPreviewLabel, onTheme: {},
        onFormat: { _ in }, onPage: { _ in }, retry: {}, send: { _ in })
        .background(CoffeePeekNativeStyle.background).foregroundStyle(CoffeePeekNativeStyle.foreground)
        .preferredColorScheme(dark ? .dark : .light)
}

#Preview("Share sheet light") { storySheetPreview(false) }
#Preview("Share sheet dark") { storySheetPreview(true) }
