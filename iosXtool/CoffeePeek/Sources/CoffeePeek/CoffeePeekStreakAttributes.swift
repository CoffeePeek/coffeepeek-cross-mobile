import ActivityKit
import Foundation

struct CoffeePeekStreakAttributes: ActivityAttributes, Sendable {
    struct ContentState: Codable, Hashable, Sendable {
        let days: Int
        let deadline: Int64
        let stage: Int
        let language: String

        var deadlineDate: Date { Date(timeIntervalSince1970: TimeInterval(deadline)) }
    }

    let accountId: String
    let day: String

    var checkInURL: URL? {
        var parts = URLComponents()
        parts.scheme = "coffeepeek"
        parts.host = "streak"
        parts.queryItems = [URLQueryItem(name: "account", value: accountId)]
        return parts.url
    }
}
