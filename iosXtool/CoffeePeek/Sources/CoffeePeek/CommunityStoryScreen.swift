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
        ScrollView {
            VStack(spacing: 16) {
                header
                preview
                pageControls
                appearance
                if let message = model.message {
                    Text(message).font(.footnote).accessibilityAddTraits(.isStaticText)
                    if !model.ready { Button(model.label("retry"), action: model.retry) }
                }
                delivery
            }.padding(20)
        }
        .background(CoffeePeekNativeStyle.background)
        .foregroundStyle(CoffeePeekNativeStyle.foreground)
        .tint(CoffeePeekNativeStyle.accent)
        .task { model.observe() }
        .onChange(of: model.active) { _, active in if !active { dismiss() } }
        .sheet(item: $model.activity) { CommunityStoryActivity(items: $0.items) }
    }

    private var header: some View {
        HStack {
            Text(model.label("title")).font(CoffeePeekNativeStyle.font(22, weight: "Bold", relativeTo: .title2))
            Spacer()
            Button { model.close(); dismiss() } label: { Image(systemName: "xmark").frame(width: 44, height: 44) }
                .accessibilityLabel(model.label("close"))
        }
    }

    private var preview: some View {
        GeometryReader { geometry in
            model.canvas.scaleEffect(geometry.size.width / 1080, anchor: .topLeading)
                .frame(width: geometry.size.width, height: geometry.size.height, alignment: .topLeading)
                .clipped().clipShape(RoundedRectangle(cornerRadius: 18))
        }.aspectRatio(9 / 16, contentMode: .fit).frame(maxWidth: 310)
            .accessibilityElement(children: .ignore).accessibilityLabel(model.source.title)
    }

    @ViewBuilder private var pageControls: some View {
        if model.pages.count > 1 {
            HStack(spacing: 20) {
                Button { model.selectPage(model.page - 1) } label: { Image(systemName: "chevron.left").frame(width: 44, height: 44) }
                    .disabled(model.page == 0).accessibilityLabel(model.label("previous"))
                Text("\(model.page + 1) / \(model.pages.count)").monospacedDigit()
                Button { model.selectPage(model.page + 1) } label: { Image(systemName: "chevron.right").frame(width: 44, height: 44) }
                    .disabled(model.page + 1 == model.pages.count).accessibilityLabel(model.label("next"))
            }.disabled(model.busy)
        }
    }

    private var appearance: some View {
        VStack(spacing: 12) {
            Picker(model.label("card"), selection: $model.dark) {
                Text(model.label("light")).tag(false)
                Text(model.label("dark")).tag(true)
            }.pickerStyle(.segmented)
            if !model.source.photos.isEmpty {
                Picker(model.label("photo"), selection: Binding(get: { model.format }, set: model.selectFormat)) {
                    Text(model.label("card")).tag(0)
                    Text(model.label("collage")).tag(1)
                    Text(model.label("photo")).tag(2)
                }.pickerStyle(.segmented)
            }
        }.disabled(model.busy)
    }

    private var delivery: some View {
        VStack(spacing: 8) {
            if !model.ready { Text(model.label("loading")).font(.footnote) }
            HStack {
                deliveryButton("instagram", symbol: "camera") { await model.send(.instagram) }
                Spacer()
                deliveryButton("save", symbol: "square.and.arrow.down") { await model.send(.save) }
                Spacer()
                deliveryButton("more", symbol: "ellipsis") { await model.send(.more) }
            }.disabled(!model.ready || model.busy)
        }
    }

    private func deliveryButton(_ label: String, symbol: String, action: @escaping @MainActor () async -> Void) -> some View {
        Button { Task { await action() } } label: {
            VStack(spacing: 8) {
                Image(systemName: symbol).font(.system(size: 23)).frame(width: 58, height: 58)
                    .background(label == "instagram" ? CoffeePeekNativeStyle.accent : CoffeePeekNativeStyle.surfaceVariant, in: Circle())
                    .foregroundStyle(label == "instagram" ? CoffeePeekNativeStyle.onAccent : CoffeePeekNativeStyle.foreground)
                Text(model.label(label)).font(CoffeePeekNativeStyle.font(13, weight: "Medium", relativeTo: .caption))
            }
        }.buttonStyle(.plain)
    }
}
