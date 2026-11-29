import Foundation

struct MetaAppEventsTestConfiguration {
    let enabled: Bool
    let appID: String
    let clientToken: String
    let release: Bool

    var isValid: Bool {
        enabled && release && (5...32).contains(appID.utf8.count) &&
            appID.utf8.allSatisfy { (48...57).contains($0) } &&
            (16...128).contains(clientToken.utf8.count) &&
            clientToken.allSatisfy { $0.isASCII && ($0.isLetter || $0.isNumber) }
    }

    static func read(_ info: [String: Any]) -> Self {
        Self(enabled: info["CoffeePeekMetaAppEventsTestEnabled"] as? String == "YES",
             appID: info["FacebookAppID"] as? String ?? "",
             clientToken: info["FacebookClientToken"] as? String ?? "",
             release: info["CoffeePeekDebug"] as? String == "NO")
    }
}

enum MetaAppEventsTrackingPermission { case unknown, authorized, denied }
enum MetaAppEventsTestAction: Equatable { case none, requestPermission, activate }
enum MetaAppEventsDistribution { case sandbox, production, unknown }

struct MetaAppEventsTestPolicy {
    let enabled: Bool
    private var activated = false
    private var permissionRequested = false

    init(configuration: MetaAppEventsTestConfiguration, distribution: MetaAppEventsDistribution) {
        enabled = configuration.isValid && distribution == .sandbox
    }

    mutating func update(consent: Bool, active: Bool,
                         tracking: MetaAppEventsTrackingPermission) -> MetaAppEventsTestAction {
        if !active {
            activated = false
            permissionRequested = false
        }
        guard enabled, consent, active else { return .none }
        guard tracking == .authorized else {
            guard tracking == .unknown, !permissionRequested else { return .none }
            permissionRequested = true
            return .requestPermission
        }
        guard !activated else { return .none }
        activated = true
        return .activate
    }
}
