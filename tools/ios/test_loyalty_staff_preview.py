"""Compile and exercise the real Swift preview state without a device or production services."""
import os
import re
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT / "iosXtool/CoffeePeek/Sources/CoffeePeek"
APP = ROOT / "iosApp/iosApp"
SWIFTC = os.environ.get("SWIFTC") or shutil.which("swiftc")
GATE = "#if DEBUG && COFFEEPEEK_LOYALTY_PREVIEW && targetEnvironment(simulator)"

CONTRACT = r"""
import Foundation

@main struct StaffPreviewChecks {
    static func main() throws {
        typealias Order = LoyaltyStaffPreviewOrder
        let now = Date(timeIntervalSince1970: 100)
        var flow = Order()
        flow.scanFixture(.redeem)
        flow.quote(now: now)
        precondition(flow == Order())

        flow.choose(.centre)
        flow.scanFixture(.accrual)
        flow.edit { $0.useEarned(true) }
        precondition(flow.basket?.applyEarned == false)
        flow.edit { $0.setCups(2); $0.useEarned(true); $0.setCups(1) }
        precondition(flow.basket?.applyEarned == false)
        flow.edit { $0.setCups(2); $0.useEarned(true); $0.setCups(6) }
        flow.quote(now: now)
        let first = flow.visibleOrder!
        precondition(first.basket.cups == 2 && first.basket.paid == 1)
        precondition(first.basket.finalStamps == 0 && first.basket.finalCoupons == 1)
        precondition(first.expires == now.addingTimeInterval(300))

        flow.confirmPaid(UUID(), loseResponse: false, now: now)
        flow.choose(.east)
        flow.scanFixture(.redeem)
        flow.quote(now: now)
        precondition(flow.visibleOrder == first && flow.point == .centre)
        flow.confirmPaid(first.id, loseResponse: true, now: now)
        precondition(flow.needsLookup)
        let checkpoint = try JSONEncoder().encode(flow)
        var resumed = try JSONDecoder().decode(Order.self, from: checkpoint)
        resumed.reconcile(UUID())
        resumed.cancelUnpaid(first.id)
        resumed.confirmPaid(first.id, loseResponse: false)
        resumed.nextGuest()
        resumed.quote()
        precondition(resumed == flow)
        resumed.reconcile(first.id)
        precondition(!resumed.needsLookup && resumed.visibleOrder?.result == .committed)
        resumed.confirmPaid(first.id, loseResponse: true)
        precondition(!resumed.needsLookup && resumed.visibleOrder?.id == first.id)

        resumed.nextGuest()
        resumed.choose(.centre)
        resumed.scanFixture(.redeem)
        precondition(resumed.basket?.paid == 0 && resumed.basket?.finalStamps == 4)
        resumed.quote(now: now)
        let second = resumed.visibleOrder!
        precondition(second.id != first.id)
        resumed.cancelUnpaid(second.id, now: now)
        resumed.confirmPaid(second.id, loseResponse: true, now: now)
        precondition(resumed.visibleOrder?.result == .cancelled && !resumed.needsLookup)
        resumed.nextGuest()
        resumed.choose(.centre)
        resumed.scanFixture(.accrual)
        precondition(resumed.basket?.finalCoupons == 2)
        resumed.choose(.east)
        precondition(resumed.basket == nil)
        resumed.scanFixture(.redeem)
        resumed.edit { $0.setCups(2); $0.useEarned(true) }
        precondition(resumed.basket?.applyEarned == false && resumed.basket?.paid == 2)
        precondition(resumed.basket?.finalStamps == 0 && resumed.basket?.finalCoupons == 1)
        resumed.quote(now: now)
        let third = resumed.visibleOrder!
        var expired = resumed
        expired.simulateExpiry(third.id)
        expired.cancelUnpaid(third.id, now: now)
        precondition(expired.visibleOrder?.result == .expired)
        resumed.confirmPaid(third.id, loseResponse: true, now: third.expires)
        resumed.reconcile(third.id)
        resumed.nextGuest()
        precondition(resumed.visibleOrder?.result == .review)
    }
}
"""


class LoyaltyStaffPreviewTest(unittest.TestCase):
    def test_isolated_launchers_and_resources(self):
        for location in [APP, SRC]:
            launch = (location / "CoffeePeekApp.swift").read_text(encoding="utf-8")
            preview, normal = launch.split(GATE, 1)[1].split("#else", 1)
            self.assertIn("WindowGroup { LoyaltyStaffPreviewScreen() }", preview)
            self.assertNotIn("PushAppDelegate", preview)
            self.assertNotIn("NativeRootView", preview)
            self.assertIn("NativeRootView(onReady:", normal)
        project = (ROOT / "iosApp/iosApp.xcodeproj/project.pbxproj").read_text(encoding="utf-8")
        for name in ("Order", "Screen"):
            self.assertEqual(project.count(f"LoyaltyStaffPreview{name}.swift in Sources"), 2)
        self.assertEqual(project.count("LoyaltyStaffPreview.strings in Resources"), 2)
        screen = (SRC / "LoyaltyStaffPreviewScreen.swift").read_text(encoding="utf-8")
        self.assertTrue(screen.startswith(GATE))
        labels = set(re.findall(r'copy\("(\w+)"\)', screen))
        labels.update("centre east discount gift payment handed reserved committed cancelled expired review unknown".split())
        for lang in ("ru", "be"):
            table = (APP / f"{lang}.lproj/LoyaltyStaffPreview.strings").read_text(encoding="utf-8")
            self.assertEqual(labels, set(re.findall(r'^"(\w+)" = ".+";$', table, re.M)))

    @unittest.skipUnless(SWIFTC, "Swift compiler required")
    def test_preview_order_contract(self):
        with tempfile.TemporaryDirectory() as work:
            runner = Path(work) / "Contracts.swift"
            runner.write_text(CONTRACT, encoding="utf-8")
            app = Path(work) / "check"
            subprocess.run([SWIFTC, "-swift-version", "6", "-strict-concurrency=complete",
                            "-DDEBUG", "-DCOFFEEPEEK_LOYALTY_PREVIEW",
                            SRC / "LoyaltyStaffPreviewOrder.swift", runner, "-o", app], check=True)
            subprocess.run([app], check=True)
