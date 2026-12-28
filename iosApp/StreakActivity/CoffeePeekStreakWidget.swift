import ActivityKit
import SwiftUI
import WidgetKit

@main
struct CoffeePeekStreakWidget: Widget {
    var body: some WidgetConfiguration {
        ActivityConfiguration(for: CoffeePeekStreakAttributes.self) { context in
            StreakLockScreen(context: context)
                .activityBackgroundTint(StreakStyle.background(context.state.stage))
                .activitySystemActionForegroundColor(StreakStyle.timer)
                .widgetURL(context.attributes.checkInURL)
        } dynamicIsland: { context in
            DynamicIsland {
                DynamicIslandExpandedRegion(.leading) { StreakTitle(state: context.state) }
                DynamicIslandExpandedRegion(.trailing) { StreakMascot(stage: context.state.stage).frame(width: 48, height: 48) }
                DynamicIslandExpandedRegion(.bottom) {
                    HStack {
                        StreakTimer(state: context.state).font(.system(size: 24, weight: .bold))
                        Spacer()
                        StreakAction(url: context.attributes.checkInURL, language: context.state.language)
                    }.foregroundStyle(StreakStyle.timer)
                }
            } compactLeading: {
                Image(systemName: "flame.fill").foregroundStyle(StreakStyle.action)
            } compactTrailing: {
                StreakTimer(state: context.state).frame(maxWidth: 62).foregroundStyle(StreakStyle.timer)
            } minimal: {
                Image(systemName: "flame.fill").foregroundStyle(StreakStyle.action)
            }.widgetURL(context.attributes.checkInURL)
        }
    }
}

private struct StreakLockScreen: View {
    let context: ActivityViewContext<CoffeePeekStreakAttributes>
    var body: some View {
        HStack(spacing: 8) {
            VStack(alignment: .leading, spacing: 4) {
                StreakTitle(state: context.state)
                StreakTimer(state: context.state).font(.system(size: 31, weight: .bold))
                    .foregroundStyle(StreakStyle.timer)
                Text(StreakCopy.untilMidnight(context.state.language))
                    .font(.system(size: 13)).foregroundStyle(StreakStyle.subtitle)
                StreakAction(url: context.attributes.checkInURL, language: context.state.language)
            }.frame(maxWidth: .infinity, alignment: .leading)
            StreakMascot(stage: context.state.stage).frame(maxWidth: 119, maxHeight: 116)
        }.padding(.horizontal, 16).padding(.vertical, 8)
            .accessibilityElement(children: .contain)
    }
}

private struct StreakTitle: View {
    let state: CoffeePeekStreakAttributes.ContentState
    var body: some View {
        Text("\(StreakCopy.title(state.days, state.language))  ·  coffeepeek.")
            .font(.system(size: 14, weight: .bold)).foregroundStyle(StreakStyle.title)
            .lineLimit(1).minimumScaleFactor(0.75)
    }
}

private struct StreakTimer: View {
    let state: CoffeePeekStreakAttributes.ContentState
    var body: some View {
        Text(timerInterval: min(Date(), state.deadlineDate)...state.deadlineDate, countsDown: true)
            .monospacedDigit().lineLimit(1).minimumScaleFactor(0.7)
    }
}

private struct StreakMascot: View {
    let stage: Int
    var body: some View {
        Image(stage >= 4 ? "StreakMinutes" : stage == 3 ? "StreakHour" : "StreakEvening")
            .resizable().scaledToFit().accessibilityHidden(true)
    }
}

private struct StreakAction: View {
    let url: URL?
    let language: String
    var body: some View {
        if let url {
            Link(destination: url) {
                Text(StreakCopy.checkIn(language)).font(.system(size: 13, weight: .bold))
                    .foregroundStyle(StreakStyle.actionText).padding(.horizontal, 18).padding(.vertical, 7)
                    .background(StreakStyle.action, in: Capsule())
            }
        }
    }
}

private enum StreakStyle {
    static let title = Color(red: 249/255, green: 223/255, blue: 171/255)
    static let timer = Color(red: 255/255, green: 248/255, blue: 233/255)
    static let subtitle = Color(red: 226/255, green: 203/255, blue: 175/255)
    static let action = Color(red: 243/255, green: 196/255, blue: 43/255)
    static let actionText = Color(red: 39/255, green: 32/255, blue: 21/255)
    static func background(_ stage: Int) -> Color {
        switch stage {
        case 4...: Color(red: 84/255, green: 45/255, blue: 26/255)
        case 3: Color(red: 68/255, green: 39/255, blue: 25/255)
        default: Color(red: 56/255, green: 34/255, blue: 24/255)
        }
    }
}

private enum StreakCopy {
    static func title(_ days: Int, _ language: String) -> String {
        let one = days % 10 == 1 && days % 100 != 11
        let few = (2...4).contains(days % 10) && !(12...14).contains(days % 100)
        let singular = language == "en" ? days == 1 : one
        let key = singular ? "streak_one" : few ? "streak_few" : "streak_many"
        return String(format: localized(key, language), days)
    }

    static func untilMidnight(_ language: String) -> String { localized("streak_midnight", language) }
    static func checkIn(_ language: String) -> String { localized("streak_check_in", language) }

    private static func localized(_ key: String, _ language: String) -> String {
        let path = Bundle.main.path(forResource: language, ofType: "lproj") ?? Bundle.main.path(forResource: "en", ofType: "lproj")
        let bundle = path.flatMap(Bundle.init(path:)) ?? .main
        return bundle.localizedString(forKey: key, value: nil, table: "StreakStrings")
    }
}
