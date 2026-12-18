#if DEBUG && COFFEEPEEK_LOYALTY_PREVIEW
import Foundation

/// Offline test double. No customer identifiers, QR payloads or payment methods.
struct LoyaltyStaffPreviewOrder: Codable, Equatable {
    enum Point: String, Codable, CaseIterable {
        case centre, east
    }

    enum GuestCode: String, Codable {
        case accrual, redeem
    }

    struct Basket: Codable, Equatable {
        let point: Point
        let code: GuestCode
        private(set) var cups = 1
        private(set) var applyEarned = false
        var isRedeeming: Bool { code == .redeem }
        var canApplyEarned: Bool { !isRedeeming && cups > 1 }

        mutating func useEarned(_ apply: Bool) {
            applyEarned = canApplyEarned && apply
        }

        var discounted: Bool { isRedeeming && point == .east }
        var paid: Int { cups - ((isRedeeming && !discounted) || applyEarned ? 1 : 0) }
        private var eligible: Int { paid - (discounted ? 1 : 0) }
        var finalStamps: Int { (4 + eligible) % 5 }
        var newCoupons: Int { (4 + eligible) / 5 - (applyEarned ? 1 : 0) }
        var finalCoupons: Int { (isRedeeming ? 0 : 1) + newCoupons }

        mutating func setCups(_ count: Int) {
            guard (1...5).contains(count) else { return }
            cups = count
            if !canApplyEarned { applyEarned = false }
        }
    }

    enum Result: String, Codable {
        case reserved, committed, cancelled, expired, review
    }

    struct Reservation: Codable, Equatable {
        let id: UUID
        let basket: Basket
        fileprivate(set) var expires: Date
        fileprivate(set) var result: Result = .reserved
    }

    /// The simulated server receipt is intentionally separate from what the counter knows.
    private(set) var point: Point?
    private(set) var basket: Basket?
    private var receipt: Reservation?
    private(set) var needsLookup = false

    var visibleOrder: Reservation? {
        guard var value = receipt else { return nil }
        if needsLookup { value.result = .reserved }
        return value
    }

    mutating func choose(_ point: Point) {
        guard receipt == nil else { return }
        self.point = point
        basket = nil // another point must scan a fresh presentation
    }

    mutating func scanFixture(_ code: GuestCode) {
        guard let point, receipt == nil, basket == nil else { return }
        basket = Basket(point: point, code: code)
    }

    mutating func edit(_ change: (inout Basket) -> Void) {
        guard var draft = basket, receipt == nil else { return }
        change(&draft)
        guard draft.point == point, draft.code == basket?.code else { return }
        basket = draft
    }

    mutating func quote(now: Date = Date()) {
        guard let basket, basket.point == point, receipt == nil else { return }
        receipt = Reservation(id: UUID(), basket: basket, expires: now.addingTimeInterval(300))
        self.basket = nil
    }

    mutating func cancelUnpaid(_ id: UUID, now: Date = Date()) {
        guard isOpen(id), let order = receipt else { return }
        receipt?.result = now < order.expires ? .cancelled : .expired
    }

    mutating func simulateExpiry(_ id: UUID) {
        guard isOpen(id) else { return }
        receipt?.expires = .distantPast
    }

    mutating func confirmPaid(_ id: UUID, loseResponse: Bool, now: Date = Date()) {
        guard isOpen(id), let order = receipt else { return }
        // A payment attested after timeout requires manual review, not a second order.
        receipt?.result = now < order.expires ? .committed : .review
        needsLookup = loseResponse
    }

    mutating func reconcile(_ id: UUID) {
        guard needsLookup, receipt?.id == id else { return }
        needsLookup = false
    }

    mutating func nextGuest() {
        guard !needsLookup, let result = receipt?.result,
              [.committed, .cancelled, .expired].contains(result) else { return }
        self = Self()
    }

    private func isOpen(_ id: UUID) -> Bool {
        !needsLookup && receipt?.id == id && receipt?.result == .reserved
    }
}
#endif
