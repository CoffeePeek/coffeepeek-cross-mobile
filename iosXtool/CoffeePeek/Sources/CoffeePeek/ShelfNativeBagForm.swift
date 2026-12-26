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
    @FocusState private var focus: Field?
    @ScaledMetric private var suggestionHeight: CGFloat = 240
    @State private var coffeeHeight: CGFloat = 240
    @State private var roasterHeight: CGFloat = 240
    private enum Field { case coffee, roaster }

    var body: some View {
        VStack(alignment: .leading, spacing: 24) {
            resultPreview
            if add.readingLabel {
                CoffeePeekNativeLoader(label: strings["shelf_label_reading"], size: 24, showsLabel: true)
            }
            coffeeField
            roasterField
            weights
            traits
            roastDate
            actions
        }
        .disabled(add.saving)
        .onChange(of: add.saving) { _, saving in if saving { focus = nil } }
        .task(id: add.landing) { if add.landing { send(.command("landed")) } }
    }

    private var repairBusy: Bool { ["Downloading", "Checking", "NeedsDownload"].contains(add.repair ?? "") }

    private var actions: some View {
        VStack(spacing: 12) {
            CoffeePeekNativeActionButton(title: strings["shelf_form_save"], busy: add.saving,
                enabled: !repairBusy) { focus = nil; send(.save(false)) }
            CoffeePeekNativeActionButton(title: strings["shelf_form_later"], primary: false,
                enabled: !repairBusy) { focus = nil; send(.save(true)) }
        }
    }

    private var resultPreview: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(strings["shelf_form_ready"]).font(CoffeePeekNativeStyle.font(.headline))
            ViewThatFits(in: .horizontal) {
                HStack(alignment: .center, spacing: 12) { previewPhoto; photoTools }
                VStack(spacing: 12) { previewPhoto; photoTools }
            }
            Text(strings[showOriginal ? "shelf_preview_original" : "shelf_preview_result"])
                .font(CoffeePeekNativeStyle.font(.small)).foregroundStyle(CoffeePeekNativeStyle.secondary)
            if showOriginal && add.scanMode != "Original" {
                CoffeePeekNativeActionButton(title: strings["shelf_use_original"], primary: false,
                    enabled: !repairBusy) { focus = nil; send(.command("useOriginal")) }
            }
        }.onChange(of: add.repaired) { _, _ in showOriginal = false }
    }

    private var previewPhoto: some View {
        Group {
            if let image = showOriginal ? original : card {
                Image(uiImage: image).resizable().scaledToFit()
                    .frame(minWidth: 180, maxWidth: 280, maxHeight: 280)
                    .clipShape(RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusCard))
                    .accessibilityLabel(strings[showOriginal ? "shelf_preview_original" : "shelf_preview_result"])
            }
        }
    }

    private var photoTools: some View {
        VStack(spacing: 12) {
            reviewIcon("square.on.square", label: showOriginal ? "shelf_preview_result" : "shelf_preview_original") {
                showOriginal.toggle()
            }
            reviewIcon("crop.rotate", label: "shelf_crop_edit") { send(.command("editBounds")) }
            reviewIcon("camera", label: "shelf_retake_camera") { send(.command("camera")) }
        }
    }

    private func reviewIcon(_ symbol: String, label: String, action: @escaping () -> Void) -> some View {
        CoffeePeekNativeChevronButton(label: strings[label], symbol: symbol) { focus = nil; action() }
            .disabled(repairBusy)
    }

    private var coffeeField: some View {
        VStack(alignment: .leading, spacing: 8) {
            fieldLabel("shelf_form_coffee")
            input("shelf_form_coffee_hint", value: add.query, field: .coffee) { send(.query($0)) }
            if add.catalogMatch {
                Label(strings["shelf_form_catalog_match"], systemImage: "checkmark.circle.fill")
                    .font(CoffeePeekNativeStyle.font(.caption)).foregroundStyle(CoffeePeekNativeStyle.secondaryAccent)
            }
            searchStatus(loading: add.searching, failed: add.searchFailed,
                empty: add.options.isEmpty && !add.catalogMatch && add.query.trimmingCharacters(in: .whitespacesAndNewlines).count >= 2)
            if !add.options.isEmpty { coffeeSuggestions }
        }
    }

    private var roasterField: some View {
        VStack(alignment: .leading, spacing: 8) {
            fieldLabel("shelf_form_roaster")
            input("shelf_form_roaster_hint", value: add.roaster, field: .roaster) { send(.roaster($0)) }
            searchStatus(loading: add.roasterSearching, failed: add.roasterSearchFailed,
                empty: focus == .roaster && add.roasterOptions.isEmpty && add.roaster.trimmingCharacters(in: .whitespacesAndNewlines).count >= 2)
            if !add.roasterOptions.isEmpty { roasterSuggestions }
        }
    }

    private func fieldLabel(_ key: String) -> some View {
        Text(strings[key]).font(CoffeePeekNativeStyle.font(.callout, weight: "Medium"))
            .foregroundStyle(CoffeePeekNativeStyle.secondary).padding(.leading, 4)
    }

    private func input(_ hint: String, value: String, field: Field, changed: @escaping (String) -> Void) -> some View {
        HStack(spacing: 12) {
            Image(systemName: "magnifyingglass").foregroundStyle(CoffeePeekNativeStyle.secondary).accessibilityHidden(true)
            TextField(strings[hint], text: Binding(get: { value }, set: changed),
                prompt: Text(strings[hint]).foregroundStyle(CoffeePeekNativeStyle.secondary))
                .focused($focus, equals: field).autocorrectionDisabled().textInputAutocapitalization(.words)
                .submitLabel(field == .coffee ? .next : .done)
                .onSubmit { focus = field == .coffee ? .roaster : nil }
                .accessibilityLabel(strings[field == .coffee ? "shelf_form_coffee" : "shelf_form_roaster"])
        }.coffeePeekNativeInputSurface()
    }

    @ViewBuilder private func searchStatus(loading: Bool, failed: Bool, empty: Bool) -> some View {
        if loading { CoffeePeekNativeLoader(label: strings["shelf_form_searching"], size: 24, showsLabel: true) }
        else if failed {
            Label(strings["shelf_form_coffee_failed"], systemImage: "exclamationmark.circle")
                .font(CoffeePeekNativeStyle.font(.caption)).foregroundStyle(CoffeePeekNativeStyle.error)
        } else if empty {
            Text(strings["shelf_form_no_matches"]).font(CoffeePeekNativeStyle.font(.caption))
                .foregroundStyle(CoffeePeekNativeStyle.secondary)
        }
    }

    private var coffeeSuggestions: some View {
        suggestions(height: $coffeeHeight) {
            ForEach(add.options, id: \.slug) { option in
                suggestion(option.title, subtitle: option.roaster) { send(.coffee(option.slug)); focus = nil }
            }
            if add.moreCoffees {
                CoffeePeekNativeActionButton(title: strings["shelf_coffee_more"], primary: false,
                    busy: add.searching) { send(.command("moreCoffees")) }
            }
        }
    }

    private var roasterSuggestions: some View {
        suggestions(height: $roasterHeight) {
            ForEach(add.roasterOptions, id: \.self) { name in
                suggestion(name) { send(.command("chooseRoaster:" + name)); focus = nil }
            }
        }
    }

    private func suggestions<Content: View>(height: Binding<CGFloat>, @ViewBuilder content: () -> Content) -> some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 8, content: content)
                .fixedSize(horizontal: false, vertical: true)
                .background {
                    GeometryReader { geometry in
                        Color.clear.preference(key: ShelfFormSuggestionHeight.self, value: geometry.size.height)
                    }
                }
        }.frame(height: min(max(48, height.wrappedValue), suggestionHeight))
            .onPreferenceChange(ShelfFormSuggestionHeight.self) { height.wrappedValue = $0 }
            .scrollDismissesKeyboard(.interactively)
    }

    private func suggestion(_ title: String, subtitle: String? = nil, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            VStack(alignment: .leading, spacing: 4) {
                Text(title).font(CoffeePeekNativeStyle.font(.body, weight: "Medium"))
                if let subtitle { Text(subtitle).font(CoffeePeekNativeStyle.font(.caption)).foregroundStyle(CoffeePeekNativeStyle.secondary) }
            }.frame(maxWidth: .infinity, minHeight: 48, alignment: .leading).padding(12)
                .contentShape(RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusBlock))
        }.buttonStyle(.plain).foregroundStyle(CoffeePeekNativeStyle.foreground)
            .background(CoffeePeekNativeStyle.surface, in: RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusBlock))
            .overlay { RoundedRectangle(cornerRadius: CoffeePeekTokens.radiusBlock).strokeBorder(CoffeePeekNativeStyle.border).allowsHitTesting(false) }
    }

    private var weights: some View {
        CoffeePeekNativeDrinkChips(options: [200, 250, 500, 1000].map { CoffeePeekNativeDrinkOption(id: String($0), title: weight($0)) },
            selected: add.grams.map { String($0.intValue) }, changed: { send(.weight($0.flatMap { Int($0) })) })
    }
    private var traits: some View {
        VStack(alignment: .leading, spacing: 12) {
            CoffeePeekNativeDrinkChips(options: options(["Beans": "shelf_grind_beans", "Ground": "shelf_grind_ground"]),
                selected: add.grind, changed: { send(.grind($0)) })
            CoffeePeekNativeDrinkChips(options: options(["Espresso": "shelf_roast_espresso", "Filter": "shelf_roast_filter"]),
                selected: add.purpose, changed: { send(.purpose($0)) })
        }
    }
    private func options(_ keys: KeyValuePairs<String, String>) -> [CoffeePeekNativeDrinkOption] {
        keys.map { CoffeePeekNativeDrinkOption(id: $0.key, title: strings[$0.value]) }
    }
    private func weight(_ grams: Int) -> String {
        grams % 1000 == 0 ? String(format: strings["shelf_weight_kg_short"], grams / 1000) : String(format: strings["shelf_weight"], grams)
    }

    private var roastDate: some View {
        VStack(alignment: .leading, spacing: 8) {
            fieldLabel("shelf_form_roasted")
            CoffeePeekNativeActionButton(title: add.roastedOn.map { strings.date($0) } ?? strings["shelf_form_roasted_pick"],
                primary: false, symbol: "calendar") {
                focus = nil
                roasted = Self.formatter.date(from: add.roastedOn ?? add.today) ?? Date()
                dateShown = true
            }
            if add.roastedOn != nil {
                CoffeePeekNativeActionButton(title: strings["shelf_form_roasted_clear"], primary: false) { send(.date(nil)) }
            }
        }.sheet(isPresented: $dateShown) { dateSheet }
    }

    private var dateSheet: some View {
        ScrollView {
            VStack(spacing: 24) {
                DatePicker(strings["shelf_form_roasted"], selection: $roasted,
                    in: ...(Self.formatter.date(from: add.today) ?? Date()), displayedComponents: .date)
                    .datePickerStyle(.graphical)
                CoffeePeekNativeActionButton(title: strings["shelf_date_done"]) {
                    send(.date(Self.formatter.string(from: roasted))); dateShown = false
                }
                CoffeePeekNativeActionButton(title: strings["shelf_cancel"], primary: false) { dateShown = false }
            }.padding(16)
        }.background(CoffeePeekNativeStyle.background).foregroundStyle(CoffeePeekNativeStyle.foreground)
            .tint(CoffeePeekNativeStyle.secondaryAccent).presentationDetents([.large]).presentationDragIndicator(.visible)
    }

    private static var formatter: DateFormatter {
        let formatter = DateFormatter()
        formatter.calendar = Calendar(identifier: .gregorian)
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "yyyy-MM-dd"
        return formatter
    }
}

private struct ShelfFormSuggestionHeight: PreferenceKey {
    static let defaultValue: CGFloat = 0
    static func reduce(value: inout CGFloat, nextValue: () -> CGFloat) { value = max(value, nextValue()) }
}

@MainActor
private func shelfFormPreview(suggestions: Bool = false) -> some View {
    let state = IosShelfAddState(step: "Form", scanner: "Ready", downloadBytes: 0, downloadDone: 0,
        downloadTotal: 0, frame: [], stages: [], failure: nil, query: "Santa Rosa", roaster: "Coffee Roaster",
        grams: KotlinInt(int: 250), grind: "Beans", purpose: "Filter", roastedOn: nil, today: "2026-11-18",
        searching: false, searchFailed: false, options: suggestions ? [IosShelfCoffee(slug: "preview", title: "Colombia Santa Rosa", roaster: "Coffee Roaster")] : [], saving: false, duplicate: false, landing: false, hints: [], message: nil, catalogMatch: !suggestions,
        cropFrame: [], cropValid: true, scanMode: "Automatic", repaired: false, canUndoRepair: false, canRepair: true,
        repair: nil, repairBytes: 0, repairDone: 0, repairTotal: 0, confirmDiscard: false, moreCoffees: false, roasterOptions: suggestions ? ["Coffee Roaster", "Another Roaster"] : [], roasterSearching: false, roasterSearchFailed: false,
        readingLabel: false, labelFailed: false, labelName: nil, labelRoaster: nil, labelWeight: nil, labelGrind: nil, labelPurpose: nil)
    return ScrollView { ShelfNativeBagForm(add: state, strings: ShelfNativeStrings("ru"), card: nil, original: nil, send: { _ in }).padding() }
        .foregroundStyle(CoffeePeekNativeStyle.foreground).background(CoffeePeekNativeStyle.background)
}
#Preview("Add bag form light") { shelfFormPreview().preferredColorScheme(.light) }
#Preview("Add bag form dark") { shelfFormPreview().preferredColorScheme(.dark) }

#Preview("Add bag suggestions light") { shelfFormPreview(suggestions: true).preferredColorScheme(.light) }
#Preview("Add bag suggestions dark large text") {
    shelfFormPreview(suggestions: true).preferredColorScheme(.dark).dynamicTypeSize(.accessibility2)
}
