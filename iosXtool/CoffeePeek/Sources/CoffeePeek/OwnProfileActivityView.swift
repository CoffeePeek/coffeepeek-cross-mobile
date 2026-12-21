import ComposeApp
import SwiftUI

struct OwnProfileActivityView: View {
    let state: IosOwnProfileActivity
    let model: OwnProfileModel
    let strings: OwnProfileStrings
    let availableWidth: CGFloat

    var body: some View {
        CoffeePeekProfileActivityCard(
            state: state, strings: strings, loadImage: profileImageLoader(model.profile), availableWidth: availableWidth,
            toggle: model.toggleActivity,
            changeMonth: { model.profile.changeMonth(offset: Int32($0)) },
            openDay: model.selectDay,
            retry: { model.profile.retryActivity(expanded: state.expanded) }
        )
    }
}

struct CoffeePeekProfileActivityCard: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @ScaledMetric(relativeTo: .body) private var minimumCellHeight: CGFloat = 44
    @State private var pagingDirection = 1
    let state: IosOwnProfileActivity
    let strings: OwnProfileStrings
    let loadImage: ProfileImageLoader
    let availableWidth: CGFloat
    let toggle: () -> Void
    let changeMonth: (Int) -> Void
    let openDay: (String) -> Void
    let retry: () -> Void
    var canExpand = true
    var dayHint: String? = nil
    private let columns = Array(repeating: GridItem(.flexible(minimum: 1), spacing: 0), count: 7)

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            calendar
            feedback
        }
    }

    private var calendar: some View {
        VStack(spacing: 0) {
            monthHeader.padding(.bottom, 8)
            if state.streakPending {
                Text(strings["history_streak_reminder"])
                    .font(CoffeePeekNativeStyle.font(13, relativeTo: .footnote))
                    .foregroundStyle(CoffeePeekNativeStyle.secondary)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.leading, 8).padding(.bottom, 8)
            }
            weekdays
            Rectangle().fill(CoffeePeekNativeStyle.border.opacity(0.4))
                .frame(height: 1).padding(.top, 10).padding(.bottom, 6)
                .accessibilityHidden(true)
            ZStack(alignment: .top) {
                dates.id(monthKey).transition(pageTransition)
            }
            .frame(height: gridHeight, alignment: .top)
            .clipped()
            .simultaneousGesture(monthSwipe)
        }
        .padding(.horizontal, 8)
        .padding(.vertical, 10)
        .background(CoffeePeekNativeStyle.surface, in: RoundedRectangle(cornerRadius: 28))
        .overlay {
            RoundedRectangle(cornerRadius: 28).strokeBorder(CoffeePeekNativeStyle.border)
                .allowsHitTesting(false)
        }
    }

    private var monthHeader: some View {
        ViewThatFits(in: .horizontal) {
            HStack(spacing: 0) {
                if state.expanded { previousMonth }
                monthTitle.fixedSize(horizontal: true, vertical: false)
                if state.expanded { nextMonth }
                Spacer(minLength: 0)
                streakChip
                if canExpand { collapseButton }
            }
            VStack(alignment: .leading, spacing: 4) {
                HStack { monthTitle; Spacer(minLength: 0); streakChip }
                HStack {
                    if state.expanded {
                        previousMonth
                        nextMonth
                    }
                    Spacer()
                    if canExpand { collapseButton }
                }
            }
        }
    }

    @ViewBuilder
    private var streakChip: some View {
        if state.streakDays > 0 {
            let label = strings.streak(Int(state.streakDays))
            CoffeePeekStreakBadge(days: Int(state.streakDays), label: label).accessibilityLabel(label)
        }
    }

    private var monthTitle: some View {
        Text(monthLabel)
            .font(CoffeePeekNativeStyle.font(17, weight: "Semibold", relativeTo: .headline))
            .foregroundStyle(CoffeePeekNativeStyle.foreground)
            .padding(.leading, state.expanded ? 0 : 8)
            .accessibilityAddTraits(.isHeader)
    }

    private var previousMonth: some View {
        calendarButton("chevron.left", key: "history_previous_month", enabled: state.canGoPrevious) { page(-1) }
    }

    private var nextMonth: some View {
        calendarButton("chevron.right", key: "history_next_month", enabled: state.canGoNext) { page(1) }
    }

    private var collapseButton: some View {
        calendarButton("chevron.down",
                       key: state.expanded ? "history_activity_collapse" : "history_activity_expand",
                       rotation: state.expanded ? -180 : 0, action: toggle)
    }

    private func calendarButton(
        _ symbol: String, key: String, enabled: Bool = true, rotation: Double = 0,
        action: @escaping () -> Void
    ) -> some View {
        Button(action: action) {
            Image(systemName: symbol).font(.system(size: 20, weight: .regular))
                .foregroundStyle(CoffeePeekNativeStyle.foreground)
                .rotationEffect(.degrees(rotation))
                .frame(width: 48, height: 48).contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .disabled(!enabled)
        .opacity(enabled ? 1 : 0.35)
        .accessibilityLabel(strings[key])
    }

    private var weekdays: some View {
        LazyVGrid(columns: columns, spacing: 0) {
            ForEach(0..<7) { index in
                Text(strings["history_weekday_\(index)"])
                    .font(CoffeePeekNativeStyle.font(12, weight: "Medium", relativeTo: .caption))
                    .foregroundStyle(CoffeePeekNativeStyle.secondary)
                    .lineLimit(1).minimumScaleFactor(0.7)
            }
        }
        .accessibilityHidden(true)
    }

    private var dates: some View {
        LazyVGrid(columns: columns, spacing: 0) {
            ForEach(0..<slotCount, id: \.self) { index in
                if index < state.days.count, let date = state.days[index].date {
                    OwnProfileActivityCell(day: state.days[index], date: date, strings: strings,
                                           loadImage: loadImage, cellWidth: cellWidth, cellHeight: cellHeight,
                                           hint: dayHint) { openDay(date) }
                        .background(CoffeePeekStreakBand(segment: state.days[index].streakSegment))
                } else {
                    OwnProfileDaySlot(height: cellHeight) { Color.clear }.accessibilityHidden(true)
                }
            }
        }
    }

    private var slotCount: Int {
        let fullWeeks = ((state.days.count + 6) / 7) * 7
        return max(7, fullWeeks)
    }

    private var monthKey: String { "\(state.year)-\(state.month)" }

    private var cellWidth: CGFloat { max(0, (availableWidth - 16) / 7) }
    private var cellHeight: CGFloat { max(cellWidth, minimumCellHeight) }
    private var gridHeight: CGFloat { cellHeight * CGFloat(slotCount / 7) }

    private var pageTransition: AnyTransition {
        guard !reduceMotion && state.expanded else { return .identity }
        return .asymmetric(
            insertion: .move(edge: pagingDirection > 0 ? .trailing : .leading).combined(with: .opacity),
            removal: .move(edge: pagingDirection > 0 ? .leading : .trailing).combined(with: .opacity)
        )
    }

    private var monthSwipe: some Gesture {
        DragGesture(minimumDistance: 30).onEnded { value in
            let translation = value.translation
            guard abs(translation.width) > abs(translation.height) * 1.5 else { return }
            page(translation.width < 0 ? 1 : -1)
        }
    }

    private func page(_ offset: Int) {
        guard state.expanded, offset < 0 ? state.canGoPrevious : state.canGoNext else { return }
        pagingDirection = offset
        changeMonth(offset)
    }

    private var monthLabel: String {
        let locale = Locale(identifier: strings.languageTag)
        let calendar = Calendar(identifier: .gregorian)
        guard let month = calendar.date(from: DateComponents(year: Int(state.year), month: Int(state.month), day: 1))
        else { return "" }
        let formatter = DateFormatter()
        formatter.locale = locale
        formatter.calendar = calendar
        formatter.dateFormat = "LLLL"
        return formatter.string(from: month).capitalized(with: locale)
    }

    @ViewBuilder
    private var feedback: some View {
        EmptyView()
    }
}

extension View {
    func ownProfileCalendarAnimation(_ activity: IosOwnProfileActivity?) -> some View {
        modifier(OwnProfileCalendarAnimation(activity: activity))
    }
}

private struct OwnProfileCalendarAnimation: ViewModifier {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    let activity: IosOwnProfileActivity?

    private var layoutKey: String {
        guard let activity else { return "" }
        return "\(activity.expanded)-\(activity.year)-\(activity.month)-\(activity.days.count)"
    }

    func body(content: Content) -> some View {
        content.animation(reduceMotion ? nil : .easeInOut(duration: 0.28), value: layoutKey)
    }
}

private struct OwnProfileDaySlot<Content: View>: View {
    let height: CGFloat
    @ViewBuilder let content: () -> Content

    var body: some View {
        Color.clear.frame(maxWidth: .infinity).frame(height: height)
            .overlay { content() }
    }
}

private struct OwnProfileActivityCell: View {
    let day: IosOwnProfileDay
    let date: String
    let strings: OwnProfileStrings
    let loadImage: ProfileImageLoader
    let cellWidth: CGFloat
    let cellHeight: CGFloat
    let hint: String?
    let open: () -> Void

    var body: some View {
        Button(action: open) {
            monthDate
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .disabled(!day.enabled)
        .opacity(day.enabled ? 1 : 0.35)
        .accessibilityLabel(ownProfileDayLabel(date, language: strings.languageTag))
        .accessibilityValue(strings.count("history_profile_day_count", Int(day.shopCount) + Int(day.homeCount)))
        .accessibilityHint(hint ?? strings[day.selected ? "profile_check_ins_clear_date" : "history_select_day"])
        .accessibilityAddTraits(day.selected ? .isSelected : [])
    }

    private var visitCount: Int { Int(day.shopCount) + Int(day.homeCount) }
    private var hasActivity: Bool { visitCount > 0 }

    private var monthDate: some View {
        OwnProfileDaySlot(height: cellHeight) {
            ZStack {
                monthMarker.padding(day.photo != nil ? 4 : hasActivity ? 8 : 4)
                if visitCount > 0 {
                    visitMarkers.frame(maxHeight: .infinity, alignment: .bottom).padding(.bottom, 4)
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(day.selected && day.photo == nil ? CoffeePeekNativeStyle.accent : .clear,
                        in: RoundedRectangle(cornerRadius: 12))
            .overlay {
                if (day.today && !day.selected) || (day.selected && day.photo != nil) {
                    RoundedRectangle(cornerRadius: 12).strokeBorder(CoffeePeekNativeStyle.accent, lineWidth: 1)
                        .allowsHitTesting(false)
                }
            }
            .padding(2)
        }
    }

    @ViewBuilder
    private var monthMarker: some View {
        if let photo = day.photo {
            OwnProfileImage(url: photo, loadImage: loadImage)
                .frame(width: photoSide, height: photoSide)
                .clipShape(RoundedRectangle(cornerRadius: 6))
                .padding(.bottom, visitCount > 0 ? 6 : 0)
        } else {
            Text(date.suffix(2).drop(while: { $0 == "0" }))
                .font(CoffeePeekNativeStyle.font(15, weight: day.today || day.selected ? "Semibold" : "Regular"))
                .foregroundStyle(day.selected ? CoffeePeekNativeStyle.color(0x1A1412) : CoffeePeekNativeStyle.foreground)
                .padding(.bottom, visitCount > 0 ? 6 : 0)
                .lineLimit(1).minimumScaleFactor(0.7)
        }
    }

    private var photoSide: CGFloat {
        max(1, min(cellWidth - 12, cellHeight - 12 - (visitCount > 0 ? 6 : 0)))
    }

    private var visitMarkers: some View {
        HStack(spacing: 2) {
            ForEach(0..<min(visitCount, 3), id: \.self) { _ in
                Circle().fill(day.selected && day.photo == nil ? CoffeePeekNativeStyle.color(0x1A1412) : CoffeePeekNativeStyle.accent)
                    .frame(width: 4, height: 4)
            }
        }
        .accessibilityHidden(true)
    }
}

/// Flame plus day count; a [label] turns it into the tinted calendar chip. Shared by profile and feed cards.
struct CoffeePeekStreakBadge: View {
    let days: Int
    var label: String? = nil
    var size: CGFloat = 13

    var body: some View {
        HStack(spacing: 3) {
            Image(systemName: "flame.fill").font(.system(size: label == nil ? size - 1 : 14, weight: .semibold))
            Text(label ?? days.formatted())
                .font(CoffeePeekNativeStyle.font(label == nil ? size : 14, weight: "Semibold", relativeTo: .footnote))
                .lineLimit(1)
        }
        .foregroundStyle(CoffeePeekNativeStyle.secondaryAccent)
        .padding(.horizontal, label == nil ? 0 : 10)
        .padding(.vertical, label == nil ? 0 : 4)
        .background {
            if label != nil { Capsule().fill(CoffeePeekNativeStyle.accent.opacity(0.16)) }
        }
    }
}

/// Full-cell band joining consecutive streak days in one calendar row ("single", "start", "middle", "end").
struct CoffeePeekStreakBand: View {
    let segment: String?

    var body: some View {
        if let segment {
            let leading: CGFloat = segment == "start" || segment == "single" ? 12 : 0
            let trailing: CGFloat = segment == "end" || segment == "single" ? 12 : 0
            UnevenRoundedRectangle(topLeadingRadius: leading, bottomLeadingRadius: leading,
                                   bottomTrailingRadius: trailing, topTrailingRadius: trailing)
                .fill(CoffeePeekNativeStyle.accent.opacity(0.22))
                .accessibilityHidden(true)
        }
    }
}

private func ownProfileDayLabel(_ value: String, language: String) -> String {
    let parts = value.split(separator: "-").compactMap { Int($0) }
    guard parts.count == 3,
          let date = Calendar(identifier: .gregorian).date(from: DateComponents(year: parts[0], month: parts[1], day: parts[2]))
    else { return value }
    return date.formatted(.dateTime.weekday(.wide).day().month(.wide).locale(Locale(identifier: language)))
}

private func ownProfileActivityPreviewDays(expanded: Bool, year: Int, month: Int, selected: String?) -> [IosOwnProfileDay] {
    let calendar = Calendar(identifier: .gregorian)
    let first = calendar.date(from: DateComponents(year: year, month: month, day: 1))!
    let today = String(format: "%04d-11-16", year)
    let dates = ownProfileActivityPreviewDateValues(expanded: expanded, year: year, month: month, selected: selected).map { value in
        let day = calendar.component(.day, from: value)
        let valueMonth = calendar.component(.month, from: value)
        let date = String(format: "%04d-%02d-%02d", calendar.component(.year, from: value), valueMonth, day)
        return IosOwnProfileDay(date: date, photo: day == 16 ? "preview://coffee" : nil,
                         shopCount: day == 10 || day == 16 ? 2 : 0, homeCount: day == 16 ? 1 : 0,
                         selected: selected == date, today: date == today, enabled: date <= today,
                         streakSegment: ["2026-11-13": "start", "2026-11-14": "middle", "2026-11-15": "end"][date])
    }
    guard expanded else { return dates }
    let blank = IosOwnProfileDay(date: nil, photo: nil, shopCount: 0, homeCount: 0,
                                 selected: false, today: false, enabled: false, streakSegment: nil)
    return Array(repeating: blank, count: (calendar.component(.weekday, from: first) + 5) % 7) + dates
}

private func ownProfileActivityPreviewDateValues(expanded: Bool, year: Int, month: Int, selected: String?) -> [Date] {
    var calendar = Calendar(identifier: .gregorian)
    calendar.firstWeekday = 2
    let first = calendar.date(from: DateComponents(year: year, month: month, day: 1))!
    if expanded {
        return calendar.range(of: .day, in: .month, for: first)!.map {
            calendar.date(byAdding: .day, value: $0 - 1, to: first)!
        }
    }
    let anchorDay = selected.flatMap { Int($0.suffix(2)) } ?? (month == 11 ? 16 : 1)
    let anchor = calendar.date(byAdding: .day, value: anchorDay - 1, to: first)!
    let start = calendar.dateInterval(of: .weekOfYear, for: anchor)!.start
    return (0..<7).map { calendar.date(byAdding: .day, value: $0, to: start)! }
}

private struct OwnProfileActivityPreview: View {
    @State var expanded: Bool
    let language: String
    let year: Int
    @State private var month = 11
    @State private var selected: String?

    init(expanded: Bool, language: String, year: Int = 2026, month: Int = 11) {
        _expanded = State(initialValue: expanded)
        self.language = language
        self.year = year
        _month = State(initialValue: month)
    }

    private var state: IosOwnProfileActivity {
        IosOwnProfileActivity(expanded: expanded, year: Int32(year), month: Int32(month), loading: false, failed: false,
                              selected: selected, canGoNext: month < 11, canGoPrevious: month > 1,
                              days: ownProfileActivityPreviewDays(expanded: expanded, year: year, month: month,
                                                                  selected: selected),
                              streakDays: 3, streakPending: true)
    }

    var body: some View {
        GeometryReader { geometry in
            ScrollView {
                VStack(spacing: 12) {
                    CoffeePeekProfileActivityCard(state: state, strings: OwnProfileStrings(languageTag: language), loadImage: { _, _ in nil },
                                           availableWidth: geometry.size.width - 32, toggle: toggle, changeMonth: changeMonth,
                                           openDay: { selected = selected == $0 ? nil : $0 }, retry: {})
                    OwnProfileTabs(selection: .checkIns, strings: OwnProfileStrings(languageTag: language),
                                   select: { _ in }, equalWidth: true)
                }
                .padding().ownProfileCalendarAnimation(state)
            }
        }
        .background(CoffeePeekNativeStyle.background)
    }

    private func toggle() {
        expanded.toggle()
    }

    private func changeMonth(_ offset: Int) {
        month += offset
        selected = nil
    }
}

#Preview("Current week light") {
    OwnProfileActivityPreview(expanded: false, language: "ru").preferredColorScheme(.light)
}

#Preview("Current week dark") {
    OwnProfileActivityPreview(expanded: false, language: "be").preferredColorScheme(.dark)
}

#Preview("Month light") {
    OwnProfileActivityPreview(expanded: true, language: "ru").preferredColorScheme(.light)
}

#Preview("Month dark") {
    OwnProfileActivityPreview(expanded: true, language: "be").preferredColorScheme(.dark)
}

#Preview("Month narrow, large text") {
    OwnProfileActivityPreview(expanded: true, language: "ru")
        .frame(width: 320).dynamicTypeSize(.accessibility2).preferredColorScheme(.light)
}

#Preview("Four weeks light") {
    OwnProfileActivityPreview(expanded: true, language: "ru", year: 2021, month: 2).preferredColorScheme(.light)
}

#Preview("Four weeks dark") {
    OwnProfileActivityPreview(expanded: true, language: "be", year: 2021, month: 2).preferredColorScheme(.dark)
}

#Preview("Five weeks light") {
    OwnProfileActivityPreview(expanded: true, language: "ru", month: 10).preferredColorScheme(.light)
}

#Preview("Five weeks dark") {
    OwnProfileActivityPreview(expanded: true, language: "be", month: 10).preferredColorScheme(.dark)
}
