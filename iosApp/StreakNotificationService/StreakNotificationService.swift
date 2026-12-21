import Foundation
import UserNotifications

final class StreakNotificationService: UNNotificationServiceExtension {
    override func didReceive(_ request: UNNotificationRequest, withContentHandler contentHandler: @escaping (UNNotificationContent) -> Void) {
        guard request.content.categoryIdentifier == "CHECK_IN_STREAK",
              let content = request.content.mutableCopy() as? UNMutableNotificationContent,
              let source = Bundle.main.url(forResource: "StreakMorning", withExtension: "png") else {
            contentHandler(request.content)
            return
        }
        do {
            let target = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString).appendingPathExtension("png")
            try FileManager.default.copyItem(at: source, to: target)
            content.attachments = [try UNNotificationAttachment(identifier: "mascot", url: target)]
        } catch { /* The system still delivers the localized notification. */ }
        contentHandler(content)
    }
}
