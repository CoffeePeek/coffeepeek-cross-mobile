import SwiftUI

struct CommunityDeleteContent: View {
    let state: CommunitySheetSnapshot
    let warning: String
    let perform: (String, String) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            Text(state.title).font(CoffeePeekNativeStyle.font(22, weight: "Semibold", relativeTo: .title2))
            Text(warning).fixedSize(horizontal: false, vertical: true)
            Button(role: .destructive) { perform("submit", "") } label: {
                HStack(spacing: 8) {
                    if state.busy { CoffeePeekNativeLoader(color: .white, size: 24) }
                    Text(state.submitLabel).font(CoffeePeekNativeStyle.font(17, weight: "Semibold"))
                }
                .frame(maxWidth: .infinity, minHeight: 44)
            }
            .buttonStyle(.borderedProminent).tint(.red)
            CoffeePeekNativeActionButton(title: state.cancelLabel, primary: false, enabled: !state.busy) {
                perform("dismiss", "")
            }
        }
        .disabled(state.busy)
    }
}

private func communityDeletePreview(busy: Bool = false) -> some View {
    CommunityDeleteContent(state: CommunitySheetSnapshot(active: true, kind: "delete", title: "Удалить чекин?", busy: busy,
        submitLabel: busy ? "Удаление…" : "Удалить", cancelLabel: "Отмена"),
        warning: "Чекин исчезнет из истории и публикаций. Это действие нельзя отменить.", perform: { _, _ in })
        .padding(16).foregroundStyle(CoffeePeekNativeStyle.foreground).background(CoffeePeekNativeStyle.background)
}

#Preview("Community delete light") { communityDeletePreview().preferredColorScheme(.light) }
#Preview("Community delete dark") { communityDeletePreview().preferredColorScheme(.dark) }
#Preview("Community deleting light") { communityDeletePreview(busy: true).preferredColorScheme(.light) }
#Preview("Community deleting dark") { communityDeletePreview(busy: true).preferredColorScheme(.dark) }
