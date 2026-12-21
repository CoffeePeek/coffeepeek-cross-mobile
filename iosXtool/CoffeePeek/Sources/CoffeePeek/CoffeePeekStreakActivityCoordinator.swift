import ActivityKit
import ComposeApp
import Foundation
import UserNotifications

@MainActor
final class CoffeePeekStreakActivityCoordinator {
    static let shared = CoffeePeekStreakActivityCoordinator()
    private var account: String?
    private var accountKnown = false
    private var observed = Set<String>()
    private var keptActivities: [String: String] = [:]

    private init() {}

    func run() async {
        await withTaskGroup(of: Void.self) { group in
            if #available(iOS 17.2, *) {
                group.addTask { await self.observeStartTokens() }
            }
            group.addTask { await self.observeActivities() }
            await group.waitForAll()
        }
    }

    func refresh() {
        let language = UserDefaults.standard.string(forKey: "coffeepeek_language_tag")
            ?? Locale.preferredLanguages.first ?? "en"
        NativePushBridge.shared.updateStreakEnvironment(timeZone: TimeZone.current.identifier, language: language)
        if #available(iOS 17.2, *) {
            let token = ActivityAuthorizationInfo().areActivitiesEnabled
                ? Activity<CoffeePeekStreakAttributes>.pushToStartToken : nil
            NativePushBridge.shared.updateStreakStartToken(token: token.map(Self.hex))
        }
        for activity in Activity<CoffeePeekStreakAttributes>.activities { register(activity) }
    }

    @available(iOS 17.2, *)
    private func observeStartTokens() async {
        for await token in Activity<CoffeePeekStreakAttributes>.pushToStartTokenUpdates {
            if Task.isCancelled { return }
            NativePushBridge.shared.updateStreakStartToken(token: Self.hex(token))
        }
    }

    private func observeActivities() async {
        await withTaskGroup(of: Void.self) { group in
            for activity in Activity<CoffeePeekStreakAttributes>.activities where observed.insert(activity.id).inserted {
                let id = activity.id
                group.addTask { await self.observe(id) }
            }
            for await activity in Activity<CoffeePeekStreakAttributes>.activityUpdates {
                if Task.isCancelled { break }
                let id = activity.id
                if observed.insert(id).inserted { group.addTask { await self.observe(id) } }
            }
            group.cancelAll()
        }
    }

    // Activity is not Sendable: pass its id across tasks and end it from a fresh lookup.
    private func observe(_ id: String) async {
        defer { observed.remove(id) }
        guard let activity = Activity<CoffeePeekStreakAttributes>.activities.first(where: { $0.id == id }) else { return }
        if accountKnown && (activity.attributes.accountId.lowercased() != account?.lowercased() || !keep(activity)) {
            await Self.end(id)
            return
        }
        register(activity)
        for await token in activity.pushTokenUpdates {
            if Task.isCancelled { return }
            if account?.lowercased() == activity.attributes.accountId.lowercased(), let account {
                NativePushBridge.shared.updateStreakActivity(userId: account, token: Self.hex(token), day: activity.attributes.day)
            }
        }
    }

    private func register(_ activity: Activity<CoffeePeekStreakAttributes>) {
        guard let account, activity.attributes.accountId.lowercased() == account.lowercased(),
              keep(activity), let token = activity.pushToken else { return }
        NativePushBridge.shared.updateStreakActivity(userId: account, token: Self.hex(token), day: activity.attributes.day)
    }

    private func keep(_ activity: Activity<CoffeePeekStreakAttributes>) -> Bool {
        let day = activity.attributes.day
        if let kept = keptActivities[day], kept != activity.id,
           Activity<CoffeePeekStreakAttributes>.activities.contains(where: { $0.id == kept }) { return false }
        keptActivities[day] = activity.id
        return true
    }

    func accountChanged(_ next: String?) async {
        if account != next { keptActivities.removeAll() }
        account = next
        accountKnown = true
        for activity in Activity<CoffeePeekStreakAttributes>.activities where activity.attributes.accountId.lowercased() != next?.lowercased() {
            await activity.end(nil, dismissalPolicy: .immediate)
        }
        refresh()
    }

    func clear(user: String) async {
        let center = UNUserNotificationCenter.current()
        let notices = await center.deliveredNotifications()
        let ids = notices.filter { $0.request.content.categoryIdentifier == "CHECK_IN_STREAK"
            && ($0.request.content.userInfo["userId"] as? String)?.lowercased() == user.lowercased() }.map { $0.request.identifier }
        center.removeDeliveredNotifications(withIdentifiers: ids)
        for activity in Activity<CoffeePeekStreakAttributes>.activities where activity.attributes.accountId.lowercased() == user.lowercased() {
            await activity.end(nil, dismissalPolicy: .immediate)
        }
        if account?.lowercased() == user.lowercased() {
            NativePushBridge.shared.updateStreakActivity(userId: user, token: nil, day: nil)
        }
    }

    private nonisolated static func end(_ id: String) async {
        for activity in Activity<CoffeePeekStreakAttributes>.activities where activity.id == id {
            await activity.end(nil, dismissalPolicy: .immediate)
        }
    }

    private static func hex(_ token: Data) -> String { token.map { String(format: "%02x", $0) }.joined() }
}
