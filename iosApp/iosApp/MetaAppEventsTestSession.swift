import AppTrackingTransparency
import ComposeApp
import FBSDKCoreKit
import SwiftUI

@MainActor
final class MetaAppEventsTestSession: ObservableObject {
    private var policy = MetaAppEventsTestPolicy(
        configuration: .read(Bundle.main.infoDictionary ?? [:]),
        receiptName: Bundle.main.appStoreReceiptURL?.lastPathComponent)
    private var consent: IosMetaAppEventsConsent?
    private var authorization: Task<Void, Never>?
    private var initialized = false
    private var active = false

    func run() async {
        guard policy.enabled else { return }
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
        let action = policy.update(consent: allowed,
            active: active && UIApplication.shared.applicationState == .active, tracking: trackingPermission)
        if !allowed || !active || trackingPermission != .authorized { pause() }
        switch action {
        case .none: break
        case .requestPermission: requestPermission()
        case .activate: activate()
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
        authorization = Task { [weak self] in
            _ = await ATTrackingManager.requestTrackingAuthorization()
            guard !Task.isCancelled else { return }
            self?.authorization = nil
            self?.refresh()
        }
    }

    private func activate() {
        guard consent?.current.allowed == true, trackingPermission == .authorized else { return }
        if !initialized {
            Settings.shared.isAutoLogAppEventsEnabled = false
            Settings.shared.isAdvertiserIDCollectionEnabled = false
            Settings.shared.isMetaDataCollectionEnabled = false
            Settings.shared.isAutoLogProductImprovementEnabled = false
            Settings.shared.isSKAdNetworkReportEnabled = false
            _ = ApplicationDelegate.shared.application(UIApplication.shared, didFinishLaunchingWithOptions: nil)
            AppEvents.shared.flushBehavior = .explicitOnly
            initialized = true
        }
        Settings.shared.isAdvertiserIDCollectionEnabled = true
        AppEvents.shared.activateApp()
        AppEvents.shared.logEvent(AppEvents.Name("coffeepeek_testflight_launch"))
        AppEvents.shared.flush()
    }

    private func pause() {
        guard initialized else { return }
        Settings.shared.isAdvertiserIDCollectionEnabled = false
        Settings.shared.isAutoLogAppEventsEnabled = false
    }
}
