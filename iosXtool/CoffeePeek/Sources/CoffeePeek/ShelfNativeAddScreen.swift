import ComposeApp
import SwiftUI

struct ShelfNativeAddScreen: View {
    @ObservedObject var model: ShelfNativeModel
    @State private var notice: String?
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    private var strings: ShelfNativeStrings { model.strings }
    private var add: IosShelfAddState? { model.state.add }

    var body: some View {
        Group {
            if let add, add.step == "Camera" { ShelfNativeCameraScreen(model: model) }
            else if let add, add.step == "Crop" {
                content(add).padding(16).frame(maxWidth: .infinity, maxHeight: .infinity)
                    .safeAreaInset(edge: .top) {
                        ShelfNativeHeader(title: strings["shelf_add_title"], back: strings["shelf_add_close"]) { model.action("cancelBounds") }
                    }
            } else { standardContent }
        }
        .task(id: add?.step) {
            notice = add?.step == "Form" ? add?.hints.map { strings.reason($0) }.joined(separator: " · ") : nil
            if notice?.isEmpty == true { notice = nil }
        }
        .modifier(ShelfNativeScanDialogs(add: add, strings: strings, action: { model.action($0) }))
        .alert(strings["shelf_duplicate_title"], isPresented: Binding(get: { add?.duplicate == true }, set: { if !$0 { model.action("cancelDuplicate") } })) {
            Button(strings["shelf_duplicate_confirm"]) { model.action("duplicate") }
            Button(strings["shelf_cancel"], role: .cancel) { model.action("cancelDuplicate") }
        } message: { Text(strings["shelf_duplicate_message"]) }
    }

    private var standardContent: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                if let add { content(add) }
                if let message = add?.message { formMessage(message) }
            }.padding(16)
        }
        .scrollDismissesKeyboard(.interactively)
        .safeAreaInset(edge: .top) {
            ShelfNativeHeader(title: strings["shelf_add_title"], back: strings["shelf_add_close"]) { model.action("close") }
        }
        .safeAreaInset(edge: .bottom, spacing: 0) {
            if let notice {
                ShopDetailToastView(message: notice, dismissLabel: strings["shelf_sheet_close"], dismiss: { self.notice = nil })
            }
        }
    }

    private func formMessage(_ message: String) -> some View {
        VStack(spacing: 12) {
            Text(strings.addMessage(message)).font(CoffeePeekNativeStyle.font(.callout)).multilineTextAlignment(.center)
            CoffeePeekNativeActionButton(title: strings["shelf_sheet_close"], primary: false) { model.action("dismiss") }
        }.frame(maxWidth: .infinity).padding(16)
    }

    @ViewBuilder private func content(_ add: IosShelfAddState) -> some View {
        switch add.step {
        case "Form": ShelfNativeBagForm(add: add, strings: strings, card: model.screen.photo(card: true),
            original: model.screen.photo(card: false), send: model.send)
        case "Crop": ShelfNativeCropEditor(image: model.screen.photo(card: false),
            points: add.cropFrame.map { CGPoint(x: Double($0.x), y: Double($0.y)) }, valid: add.cropValid,
            strings: strings, move: { model.send(.corner($0, $1, $2)) },
            apply: { model.action("applyBounds") }, cancel: { model.action("cancelBounds") })
        case "Preparing": preparation(add)
        case "Scanning", "Revealing": progress(add)
        case "Retake": retake(add)
        default: intro(add)
        }
    }

    private func intro(_ add: IosShelfAddState) -> some View {
        VStack(alignment: .leading, spacing: 20) {
            Text(strings["shelf_scan_intro_title"]).font(CoffeePeekNativeStyle.font(.title3))
            ShelfNativeScanExample(strings: strings)
            Text(strings["shelf_scan_intro_body"]).foregroundStyle(CoffeePeekNativeStyle.secondary)
            tips
            preparationStatus(add)
            photoActions
        }
    }

    private var tips: some View {
        VStack(alignment: .leading, spacing: 8) {
            ForEach(["whole", "straight", "clean"], id: \.self) { key in
                Label(strings["shelf_scan_tip_\(key)"], systemImage: "checkmark")
            }
        }
    }
    private var photoActions: some View {
        VStack(spacing: 12) {
            CoffeePeekNativeActionButton(title: strings["shelf_scan_camera"], symbol: "camera") { model.action("camera") }
            CoffeePeekNativeActionButton(title: strings["shelf_scan_gallery"], primary: false) { model.screen.gallery() }
        }.frame(maxWidth: .infinity)
    }

    private func preparation(_ add: IosShelfAddState) -> some View {
        VStack(alignment: .leading, spacing: 20) {
            photo(add)
            Text(strings["shelf_prepare_title"]).font(CoffeePeekNativeStyle.font(.title3))
            Text(strings["shelf_prepare_body"])
            preparationStatus(add)
            recovery(add)
            photoActions
        }
    }

    @ViewBuilder private func preparationStatus(_ add: IosShelfAddState) -> some View {
        if add.scanner == "Checking" || add.scanner == "NeedsDownload" {
            CoffeePeekNativeLoader(label: strings["shelf_scanner_checking"], size: 32, showsLabel: true)
        } else if add.scanner == "Downloading" {
            CoffeePeekNativeLoader(label: strings["shelf_scanner_downloading_unknown"], size: 32, showsLabel: true)
            if add.downloadTotal > 0 && add.downloadDone > 0 {
                Text(min(1, max(0, Double(add.downloadDone) / Double(add.downloadTotal))), format: .percent).monospacedDigit()
            }
        } else if add.scanner == "DownloadFailed" {
            ShelfNativeStatus(message: strings["shelf_scanner_download_failed"], retry: strings["shelf_retry"]) {
                model.action("download")
            }
        } else if add.scanner == "Disabled" {
            Text(strings["shelf_scanner_disabled"])
        }
    }

    private func progress(_ add: IosShelfAddState) -> some View {
        VStack(alignment: .leading, spacing: 20) {
            photo(add, reveal: true)
            scanStages(add, neutral: add.step != "Scanning")
            if add.frame.isEmpty { CoffeePeekNativeLoader(label: strings["shelf_scan_title"], size: 24).frame(maxWidth: .infinity) }
            if add.repaired {
                CoffeePeekNativeActionButton(title: strings["shelf_repair_cancel"], primary: false) {
                    model.action("cancelRepair")
                }
            }
            recovery(add)
        }
        .task(id: add.step) {
            if add.step == "Revealing" {
                if !reduceMotion { try? await Task.sleep(for: .milliseconds(350)) }
                guard !Task.isCancelled else { return }
                model.action("revealed")
            }
        }
    }

    private func retake(_ add: IosShelfAddState) -> some View {
        VStack(alignment: .leading, spacing: 20) {
            photo(add)
            Text(strings["shelf_retake_title"]).font(CoffeePeekNativeStyle.font(.title3))
            if let failure = add.failure {
                Text(strings.scanIssue(failure))
            }
            scanStages(add, neutral: true)
            recovery(add)
            photoActions
        }
    }
    private func scanStages(_ add: IosShelfAddState, neutral: Bool) -> some View {
        let current = neutral ? nil : add.stages.first { $0.status != "Done" }?.name
        return ForEach(add.stages, id: \.name) { stage in
            let running = stage.name == current
            VStack(alignment: .leading, spacing: 4) {
                Label(stageText(stage.name, completed: stage.status == "Done", neutral: !running && stage.status != "Done"),
                    systemImage: stageSymbol(stage.status, result: neutral))
                if neutral { ForEach(stage.reasons, id: \.self) { Text(strings.reason($0)).font(CoffeePeekNativeStyle.font(.caption)) } }
            }.foregroundStyle(stage.status == "Done" ? CoffeePeekNativeStyle.secondaryAccent : CoffeePeekNativeStyle.secondary)
        }
    }
    private func stageSymbol(_ status: String, result: Bool) -> String {
        if status == "Done" { return "checkmark.circle.fill" }
        guard result else { return "circle" }
        switch status {
        case "Skipped": return "minus.circle"
        case "Warning", "Failed": return "exclamationmark.circle"
        default: return "circle"
        }
    }
    private func stageText(_ name: String, completed: Bool = true, neutral: Bool = false) -> String {
        let keys = ["Segmentation": "found", "Front": "front", "Repair": "repair", "Soften": "soften"]
        let suffix = neutral ? "_label" : completed ? "" : "_running"
        return strings["shelf_scan_stage_\(keys[name] ?? "found")\(suffix)"]
    }
    private func recovery(_ add: IosShelfAddState) -> some View {
        ShelfNativeScanRecovery(strings: strings, busy: add.saving, action: { model.action($0) })
    }
    @ViewBuilder private func photo(_ add: IosShelfAddState, reveal: Bool = false) -> some View {
        if let image = model.screen.photo(card: false) {
            Image(uiImage: image).resizable().scaledToFit().overlay {
                if reveal && add.frame.count == 4 {
                    ShelfNativeFrameReveal(frame: add.frame.map { CGPoint(x: Double($0.x), y: Double($0.y)) })
                        .id(add.frame.flatMap { [$0.x, $0.y] })
                }
                else {
                    GeometryReader { geometry in
                        Path { path in
                            guard let first = add.frame.first else { return }
                            path.move(to: CGPoint(x: Double(first.x) * geometry.size.width, y: Double(first.y) * geometry.size.height))
                            for point in add.frame.dropFirst() { path.addLine(to: CGPoint(x: Double(point.x) * geometry.size.width, y: Double(point.y) * geometry.size.height)) }
                            path.closeSubpath()
                        }.stroke(CoffeePeekNativeStyle.accent, lineWidth: 2)
                    }
                }
            }.frame(maxHeight: 400).clipShape(RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusPhoto)).accessibilityHidden(true)
        }
    }
}
