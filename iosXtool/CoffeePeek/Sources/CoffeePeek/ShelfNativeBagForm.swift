import ComposeApp
import SwiftUI

struct ShelfNativeBagForm: View {
    let add: IosShelfAddState
    let strings: ShelfNativeStrings
    let card: UIImage?
    let original: UIImage?
    let send: (ShelfNativeAddIntent) -> Void
    @State private var showOriginal = false
    @State private var dateShown = false
    @State private var roasted = Date()
    @State private var notice: String?

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            resultPreview
            labelSuggestions
            coffeeField
            roasterField
            weights
            traits
            roastDate
            CoffeePeekNativeActionButton(title: strings["shelf_form_save"], busy: add.saving,
                enabled: !repairBusy) { send(.save(false)) }
            Button(strings["shelf_form_later"]) { send(.save(true)) }.frame(maxWidth: .infinity).disabled(repairBusy)
        }
        .overlay(alignment: .top) {
            if let notice { Text(notice).font(.footnote).padding(12)
                .background(.regularMaterial, in: RoundedRectangle(cornerRadius: 12)).allowsHitTesting(false) }
        }
        .task {
            if !add.hints.isEmpty {
                notice = add.hints.map { strings.reason($0) }.joined(separator: " · ")
                try? await Task.sleep(for: .seconds(4))
                notice = nil
            }
        }
        .disabled(add.saving)
        .task(id: add.landing) { if add.landing { send(.command("landed")) } }
    }

    private var repairBusy: Bool { add.repair == "Downloading" || add.repair == "Checking" || add.repair == "NeedsDownload" }

    private var resultPreview: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(strings["shelf_form_ready"]).font(.headline)
            HStack(spacing: 8) {
                if let image = showOriginal ? original : card {
                    Image(uiImage: image).resizable().scaledToFit().frame(maxWidth: .infinity).frame(height: 300)
                        .overlay(alignment: .bottomTrailing) {
                            reviewIcon("camera", label: "shelf_retake_camera") { send(.command("camera")) }.padding(8)
                        }
                }
                VStack(spacing: 12) {
                    reviewIcon("square.on.square", label: showOriginal ? "shelf_preview_result" : "shelf_preview_original") {
                        showOriginal.toggle()
                    }
                    reviewIcon("crop.rotate", label: "shelf_crop_edit") { send(.command("editBounds")) }

                }
            }
            Text(strings[showOriginal ? "shelf_preview_original" : "shelf_preview_result"])
                .font(.caption).foregroundStyle(CoffeePeekNativeStyle.secondary)
            if showOriginal && add.scanMode != "Original" {
                Button(strings["shelf_use_original"]) { send(.command("useOriginal")) }
            }
        }.onChange(of: add.repaired) { _, _ in showOriginal = false }
    }

    private func reviewIcon(_ symbol: String, label: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: symbol).frame(width: 48, height: 48)
                .background(.ultraThinMaterial, in: Circle())
        }.buttonStyle(.plain).accessibilityLabel(strings[label]).disabled(repairBusy)
    }

    private var roasterField: some View {
        VStack(alignment: .leading, spacing: 8) {
            TextField(strings["shelf_form_roaster_hint"], text: Binding(get: { add.roaster }, set: { send(.roaster($0)) }))
                .textFieldStyle(.roundedBorder).autocorrectionDisabled()
            if add.roasterSearching { CoffeePeekNativeLoader(label: strings["shelf_form_roaster"], size: 24) }
            if add.roasterSearchFailed { Text(strings["shelf_form_coffee_failed"]).font(.footnote) }
            if !add.roasterOptions.isEmpty {
                ScrollView {
                    LazyVStack(alignment: .leading) {
                        ForEach(add.roasterOptions, id: \.self) { name in
                            Button { send(.command("chooseRoaster:" + name)) } label: {
                                Text(name).font(.headline).frame(maxWidth: .infinity, minHeight: 48, alignment: .leading).padding(8)
                            }.buttonStyle(.plain).background(CoffeePeekNativeStyle.surfaceVariant, in: RoundedRectangle(cornerRadius: 12))
                        }
                    }
                }.frame(height: min(CGFloat(add.roasterOptions.count) * 52, 200))
            }
        }
    }

    private var labelSuggestions: some View {
        VStack(alignment: .leading, spacing: 8) {
            if add.readingLabel { CoffeePeekNativeLoader(label: strings["shelf_label_reading"], size: 24, showsLabel: true) }

        }
    }

    private var coffeeField: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(strings["shelf_form_coffee"]).font(.headline)
            TextField(strings["shelf_form_coffee_hint"], text: Binding(get: { add.query }, set: { send(.query($0)) }))
                .textFieldStyle(.roundedBorder).autocorrectionDisabled()
            if add.catalogMatch {
                Label(strings["shelf_form_catalog_match"], systemImage: "checkmark.circle.fill")
                    .font(.caption).foregroundStyle(CoffeePeekNativeStyle.accent)
            }
            if add.searching { CoffeePeekNativeLoader(label: strings["shelf_form_coffee"], size: 24) }
            if add.searchFailed { Text(strings["shelf_form_coffee_failed"]).font(.footnote).foregroundStyle(CoffeePeekNativeStyle.secondary) }
            if !add.options.isEmpty {
                ScrollView { LazyVStack(alignment: .leading) {
            ForEach(add.options, id: \.slug) { option in
                Button { send(.coffee(option.slug)) } label: {
                    VStack(alignment: .leading, spacing: 4) {
                        Text(option.title).font(.headline)
                        Text(option.roaster).font(.subheadline).foregroundStyle(CoffeePeekNativeStyle.secondary)
                    }.frame(maxWidth: .infinity, alignment: .leading).padding(8)
                }.buttonStyle(.plain).background(CoffeePeekNativeStyle.surfaceVariant, in: RoundedRectangle(cornerRadius: 12))
            }
                    if add.moreCoffees {
                        Button(strings["shelf_coffee_more"]) { send(.command("moreCoffees")) }.disabled(add.searching)
                    }
                } }.frame(height: min(CGFloat(add.options.count) * 72, 240))
            }
        }
    }

    private var weights: some View {
        LazyVGrid(columns: [GridItem(.adaptive(minimum: 65))], spacing: 8) {
            ForEach([200, 250, 500, 1000] as [Int], id: \.self) { grams in
                let selected = add.grams?.intValue == grams
                Button(String(format: strings["shelf_weight"], grams)) {
                    send(.weight(selected ? nil : grams))
                }
                .buttonStyle(.bordered).tint(selected ? CoffeePeekNativeStyle.accent : CoffeePeekNativeStyle.secondary)
                .accessibilityAddTraits(selected ? .isSelected : [])
            }
        }
    }
    private var traits: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                trait("Beans", key: "shelf_grind_beans", selected: add.grind) { send(.grind($0)) }
                trait("Ground", key: "shelf_grind_ground", selected: add.grind) { send(.grind($0)) }
            }
            HStack {
                trait("Espresso", key: "shelf_roast_espresso", selected: add.purpose) { send(.purpose($0)) }
                trait("Filter", key: "shelf_roast_filter", selected: add.purpose) { send(.purpose($0)) }
            }
        }
    }
    private func trait(_ value: String, key: String, selected: String?, choose: @escaping (String?) -> Void) -> some View {
        Button(strings[key]) { choose(selected == value ? nil : value) }
            .buttonStyle(.bordered).tint(selected == value ? CoffeePeekNativeStyle.accent : CoffeePeekNativeStyle.secondary)
            .accessibilityAddTraits(selected == value ? .isSelected : [])
    }

    private var roastDate: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(strings["shelf_form_roasted"]).font(.subheadline)
            HStack {
                Button(add.roastedOn ?? strings["shelf_form_roasted_pick"]) {
                    roasted = Self.formatter.date(from: add.roastedOn ?? add.today) ?? Date()
                    dateShown = true
                }
                if add.roastedOn != nil { Button(strings["shelf_form_roasted_clear"]) { send(.date(nil)) } }
            }
        }
        .sheet(isPresented: $dateShown) {
            VStack(spacing: 16) {
                DatePicker(strings["shelf_form_roasted"], selection: $roasted,
                    in: ...(Self.formatter.date(from: add.today) ?? Date()), displayedComponents: .date)
                    .datePickerStyle(.graphical)
                Button(strings["shelf_date_done"]) { send(.date(Self.formatter.string(from: roasted))); dateShown = false }
            }.padding().presentationDetents([.medium, .large])
        }
    }
    private static var formatter: DateFormatter {
        let formatter = DateFormatter()
        formatter.calendar = Calendar(identifier: .gregorian)
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "yyyy-MM-dd"
        return formatter
    }
}

@MainActor
private func shelfFormPreview() -> some View {
    let state = IosShelfAddState(step: "Form", scanner: "Ready", downloadBytes: 0, downloadDone: 0,
        downloadTotal: 0, frame: [], stages: [], failure: nil, query: "Santa Rosa", roaster: "Coffee Roaster",
        grams: KotlinInt(int: 250), grind: "Beans", purpose: "Filter", roastedOn: nil, today: "2026-11-18",
        searching: false, searchFailed: false, options: [], saving: false, duplicate: false, landing: false, hints: [], message: nil, catalogMatch: true,
        cropFrame: [], cropValid: true, scanMode: "Automatic", repaired: false, canUndoRepair: false, canRepair: true,
        repair: nil, repairBytes: 0, repairDone: 0, repairTotal: 0, confirmDiscard: false, moreCoffees: false, roasterOptions: [], roasterSearching: false, roasterSearchFailed: false,
        readingLabel: false, labelFailed: false, labelName: nil, labelRoaster: nil, labelWeight: nil, labelGrind: nil, labelPurpose: nil)
    return ScrollView { ShelfNativeBagForm(add: state, strings: ShelfNativeStrings("ru"), card: nil, original: nil, send: { _ in }).padding() }
        .foregroundStyle(CoffeePeekNativeStyle.foreground).background(CoffeePeekNativeStyle.background)
}
#Preview("Add bag form light") { shelfFormPreview().preferredColorScheme(.light) }
#Preview("Add bag form dark") { shelfFormPreview().preferredColorScheme(.dark) }
