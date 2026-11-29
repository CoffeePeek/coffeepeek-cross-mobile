"""Execute the actual Swift gating policy; no UI, SDK, network, account or device."""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
SWIFTC = os.environ.get("SWIFTC") or shutil.which("swiftc")
CONTRACTS = r'''
@main struct MetaPolicyContracts {
    static func main() {
        validatesBuildConfiguration()
        rejectsProductionAndDebug()
        requiresBothPermissions()
        deferredPermissionWaitsForForeground()
        rechecksRevocationAfterPrompt()
        activatesOncePerForeground()
        print("Meta policy contracts passed")
    }
    static func configuration(enabled: Bool = true, release: Bool = true) -> MetaAppEventsTestConfiguration {
        MetaAppEventsTestConfiguration(enabled: enabled, appID: "123456789",
            clientToken: "fixtureclienttoken123", release: release)
    }
    static func validatesBuildConfiguration() {
        precondition(configuration().isValid)
        precondition(!configuration(enabled: false).isValid)
        precondition(!MetaAppEventsTestConfiguration.read([:]).isValid)
        precondition(!MetaAppEventsTestConfiguration(enabled: true, appID: "$(META_APP_ID)",
            clientToken: "fixtureclienttoken123", release: true).isValid)
    }
    static func rejectsProductionAndDebug() {
        for distribution in [MetaAppEventsDistribution.production, .unknown] {
            var policy = MetaAppEventsTestPolicy(configuration: configuration(), distribution: distribution)
            precondition(policy.update(consent: true, active: true, tracking: .authorized) == .none)
        }
        var debug = MetaAppEventsTestPolicy(configuration: configuration(release: false), distribution: .sandbox)
        precondition(debug.update(consent: true, active: true, tracking: .authorized) == .none)
        var disabled = MetaAppEventsTestPolicy(configuration: configuration(enabled: false), distribution: .sandbox)
        precondition(disabled.update(consent: true, active: true, tracking: .unknown) == .none)
    }
    static func requiresBothPermissions() {
        var policy = MetaAppEventsTestPolicy(configuration: configuration(), distribution: .sandbox)
        precondition(policy.update(consent: false, active: true, tracking: .authorized) == .none)
        precondition(policy.update(consent: true, active: false, tracking: .unknown) == .none)
        precondition(policy.update(consent: true, active: true, tracking: .denied) == .none)
        precondition(policy.update(consent: true, active: true, tracking: .unknown) == .requestPermission)
    }
    static func deferredPermissionWaitsForForeground() {
        var policy = MetaAppEventsTestPolicy(configuration: configuration(), distribution: .sandbox)
        precondition(policy.update(consent: true, active: true, tracking: .unknown) == .requestPermission)
        for _ in 0..<20 {
            precondition(policy.update(consent: true, active: true, tracking: .unknown) == .none)
        }
        precondition(policy.update(consent: true, active: false, tracking: .unknown) == .none)
        precondition(policy.update(consent: true, active: true, tracking: .unknown) == .requestPermission)
        precondition(policy.update(consent: true, active: true, tracking: .denied) == .none)
    }
    static func rechecksRevocationAfterPrompt() {
        var policy = MetaAppEventsTestPolicy(configuration: configuration(), distribution: .sandbox)
        precondition(policy.update(consent: true, active: true, tracking: .unknown) == .requestPermission)
        precondition(policy.update(consent: false, active: true, tracking: .authorized) == .none)
    }
    static func activatesOncePerForeground() {
        var policy = MetaAppEventsTestPolicy(configuration: configuration(), distribution: .sandbox)
        precondition(policy.update(consent: true, active: true, tracking: .authorized) == .activate)
        precondition(policy.update(consent: true, active: true, tracking: .authorized) == .none)
        precondition(policy.update(consent: false, active: true, tracking: .authorized) == .none)
        precondition(policy.update(consent: true, active: true, tracking: .authorized) == .none)
        precondition(policy.update(consent: true, active: false, tracking: .authorized) == .none)
        precondition(policy.update(consent: true, active: true, tracking: .authorized) == .activate)
    }
}
'''


@unittest.skipUnless(SWIFTC, "Swift compiler is required")
class MetaPolicyTest(unittest.TestCase):
    def test_actual_policy_with_fake_build_and_permission_state(self):
        policy = (ROOT / "iosApp/iosApp/MetaAppEventsTestPolicy.swift").read_text(encoding="utf-8")
        with tempfile.TemporaryDirectory() as directory:
            source = Path(directory) / "MetaPolicyContracts.swift"
            executable = Path(directory) / ("contracts.exe" if os.name == "nt" else "contracts")
            source.write_text(policy + CONTRACTS, encoding="utf-8")
            compiled = subprocess.run([SWIFTC, "-parse-as-library", "-swift-version", "6",
                "-strict-concurrency=complete", str(source), "-o", str(executable)], capture_output=True, text=True)
            self.assertEqual(compiled.returncode, 0, compiled.stdout + compiled.stderr)
            result = subprocess.run([str(executable)], capture_output=True, text=True, timeout=20)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn("Meta policy contracts passed", result.stdout)


if __name__ == "__main__":
    unittest.main()
