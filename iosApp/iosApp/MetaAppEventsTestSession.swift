import AppTrackingTransparency
import ComposeApp
import FBSDKCoreKit
import OSLog
import StoreKit
import SwiftUI

@MainActor
final class MetaAppEventsTestSession: ObservableObject {
    private let configuration = MetaAppEventsTestConfiguration.read(Bundle.main.infoDictionary ?? [:])
    private var policy: MetaAppEventsTestPolicy?
    private let logger = Logger(subsystem: "com.coffeepeek", category: "MetaAppEventsTest")
    private var consent: IosMetaAppEventsConsent?
    private var authorization: Task<Void, Never>?
    private var initialized = false
    private var active = false

    func run() async {
        guard configuration.isValid else { return }
        let distribution = await distribution()
        guard !Task.isCancelled else { return }
        policy = MetaAppEventsTestPolicy(configuration: configuration, distribution: distribution)
        logger.notice("Meta test distribution: \(String(describing: distribution), privacy: .public)")
        guard policy?.enabled == true else { return }
        await observeConsent()
    }

    private func distribution() async -> MetaAppEventsDistribution {
        do {
            guard case .verified(let transaction) = try await AppTransaction.shared else { return .unknown }
            return transaction.environment == .sandbox ? .sandbox : .production
        } catch { return .unknown }
    }

    private func observeConsent() async {
        let consent = IosMetaAppEventsConsent()
        self.consent = consent
        let channel = AsyncStream<Bool>.makeStream(bufferingPolicy: .bufferingNewest(1))
        let observation = consent.observe { channel.continuation.yield($0.allowed) }
        defer {
            authorization?.cancel()
            authorization = nil
            observation.close()
            consent.close()
            self.consent = nil
            channel.continuation.finish()
            pause()
        }
        active = UIApplication.shared.applicationState == .active
        for await _ in channel.stream { refresh() }
    }

    func setActive(_ value: Bool) {
        active = value
        refresh()
    }

    private func refresh() {
        let allowed = consent?.current.allowed == true && !Task.isCancelled
        let action = policy?.update(consent: allowed,
            active: active && UIApplication.shared.applicationState == .active, tracking: trackingPermission)
        if !allowed || !active || trackingPermission != .authorized { pause() }
        switch action {
        case .some(.requestPermission): requestPermission()
        case .some(.activate): activate()
        default: break
        }
    }

    private var trackingPermission: MetaAppEventsTrackingPermission {
        switch ATTrackingManager.trackingAuthorizationStatus {
        case .authorized: return .authorized
        case .notDetermined: return .unknown
        default: return .denied
        }
    }

    private func requestPermission() {
        guard authorization == nil else { return }
        logger.notice("Requesting ATT authorization")
        authorization = Task { [weak self] in
            let status = await ATTrackingManager.requestTrackingAuthorization()
            guard !Task.isCancelled else { return }
            self?.logger.notice("ATT authorization result: \(status.rawValue, privacy: .public)")
            self?.authorization = nil
            self?.refresh()
        }
    }

    private func activate() {
        guard consent?.current.allowed == true, trackingPermission == .authorized else { return }
        initializeSDK()
        Settings.shared.isAdvertiserIDCollectionEnabled = true
        AppEvents.shared.activateApp()
        AppEvents.shared.logEvent(AppEvents.Name("coffeepeek_testflight_launch"))
        AppEvents.shared.flush()
        logger.notice("Meta test launch queued and flush requested")
    }

    private func initializeSDK() {
        guard !initialized else { return }
        Settings.shared.isAutoLogAppEventsEnabled = false
        Settings.shared.isAdvertiserIDCollectionEnabled = false
        Settings.shared.isMetaDataCollectionEnabled = false
        Settings.shared.isAutoLogProductImprovementEnabled = false
        Settings.shared.isSKAdNetworkReportEnabled = false
        _ = ApplicationDelegate.shared.application(UIApplication.shared, didFinishLaunchingWithOptions: nil)
        AppEvents.shared.flushBehavior = .explicitOnly
        initialized = true
    }

    private func pause() {
        guard initialized else { return }
        Settings.shared.isAdvertiserIDCollectionEnabled = false
        Settings.shared.isAutoLogAppEventsEnabled = false
    }
}
