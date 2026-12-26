import ComposeApp
import SwiftUI

/// Model-free routes remain available when automatic processing cannot produce a card.
struct ShelfNativeScanRecovery: View {
    let strings: ShelfNativeStrings
    let busy: Bool
    let action: (String) -> Void

    var body: some View {
        VStack(spacing: 12) {
            CoffeePeekNativeActionButton(title: strings["shelf_crop_edit"], primary: false,
                symbol: "crop.rotate", enabled: !busy) { action("editBounds") }
            CoffeePeekNativeActionButton(title: strings["shelf_use_original"], primary: false,
                symbol: "photo", enabled: !busy) { action("useOriginal") }
        }
    }
}

struct ShelfNativeRepairControls: View {
    let add: IosShelfAddState
    let strings: ShelfNativeStrings
    let action: (String) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            if preparing { downloading }
            else if add.canUndoRepair {
                Text(strings["shelf_repair_result"]).font(CoffeePeekNativeStyle.font(.caption)).foregroundStyle(CoffeePeekNativeStyle.secondary)
                CoffeePeekNativeActionButton(title: strings["shelf_repair_undo"], primary: false,
                    enabled: !add.saving) { action("undoRepair") }
            }
        }
    }

    private var preparing: Bool {
        add.repair == "Downloading" || add.repair == "Checking" || add.repair == "NeedsDownload"
    }

    private var downloading: some View {
        VStack(spacing: 10) {
            CoffeePeekNativeLoader(label: strings["shelf_repair_downloading"], size: 24, showsLabel: true)
            if add.repairTotal > 0 && add.repairDone > 0 {
                Text(min(1, max(0, Double(add.repairDone) / Double(add.repairTotal))), format: .percent).monospacedDigit()
            }
            Button(strings["shelf_repair_cancel"]) { action("cancelRepair") }
        }.frame(maxWidth: .infinity)
    }
}

/// Leaving the form is confirmed; preparing the scanner never requires a download decision.
struct ShelfNativeScanDialogs: ViewModifier {
    let add: IosShelfAddState?
    let strings: ShelfNativeStrings
    let action: (String) -> Void

    func body(content: Content) -> some View {
        content
            .alert(strings["shelf_discard_title"], isPresented: discardPresented) {
                Button(strings["shelf_discard_confirm"], role: .destructive) { action("confirmClose") }
                Button(strings["shelf_discard_cancel"], role: .cancel) { action("cancelClose") }
            } message: { Text(strings["shelf_discard_message"]) }
    }

    private var discardPresented: Binding<Bool> {
        Binding(get: { add?.confirmDiscard == true }, set: { if !$0 { action("cancelClose") } })
    }
}

#Preview("Recovery light") {
    ShelfNativeScanRecovery(strings: ShelfNativeStrings("ru"), busy: false, action: { _ in })
        .padding().background(CoffeePeekNativeStyle.background).preferredColorScheme(.light)
}
#Preview("Recovery dark") {
    ShelfNativeScanRecovery(strings: ShelfNativeStrings("ru"), busy: false, action: { _ in })
        .padding().background(CoffeePeekNativeStyle.background).preferredColorScheme(.dark)
}

@MainActor
private func shelfRepairPreparationPreview(_ status: String) -> some View {
    let add = IosShelfAddState(step: "Form", scanner: "Ready", downloadBytes: 0, downloadDone: 0,
        downloadTotal: 0, frame: [], stages: [], failure: nil, query: "Santa Rosa", roaster: "Coffee Roaster",
        grams: nil, grind: nil, purpose: nil, roastedOn: nil, today: "2026-12-07",
        searching: false, searchFailed: false, options: [], saving: false, duplicate: false, landing: false, hints: [], message: nil, catalogMatch: false,
        cropFrame: [], cropValid: true, scanMode: "Automatic", repaired: false, canUndoRepair: false, canRepair: true,
        repair: status, repairBytes: 0, repairDone: 15_000_000, repairTotal: 30_000_000, confirmDiscard: false, moreCoffees: false, roasterOptions: [], roasterSearching: false, roasterSearchFailed: false,
        readingLabel: false, labelFailed: false, labelName: nil, labelRoaster: nil, labelWeight: nil, labelGrind: nil, labelPurpose: nil)
    return ShelfNativeRepairControls(add: add, strings: ShelfNativeStrings("ru"), action: { _ in })
        .padding().foregroundStyle(CoffeePeekNativeStyle.foreground).background(CoffeePeekNativeStyle.background)
}

#Preview("Preparing repair light") { shelfRepairPreparationPreview("Downloading").preferredColorScheme(.light) }
#Preview("Preparing repair dark") { shelfRepairPreparationPreview("Downloading").preferredColorScheme(.dark) }
