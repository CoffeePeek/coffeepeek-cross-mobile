"""Keep expanded Discovery map actions in one non-overlapping SwiftUI rail."""
from pathlib import Path
import re
import unittest

SOURCE = Path(__file__).resolve().parents[2] / "iosXtool/CoffeePeek/Sources/CoffeePeek"
CONTROLS = (SOURCE / "DiscoveryMapControls.swift").read_text(encoding="utf-8")
SCREEN = (SOURCE / "DiscoveryNativeScreen.swift").read_text(encoding="utf-8")


class DiscoveryMapControlsTest(unittest.TestCase):
    def test_expanded_map_uses_one_right_hand_rail_above_the_selection(self):
        self.assertIn("if state.mapExpanded { expandedMap.transition(", SCREEN)
        self.assertIn(
            "DiscoveryMapControls(state: state, actions: actions, headerHeight: headerHeight)", SCREEN
        )

        layout = CONTROLS.split("var body: some View {", 1)[1].split(
            "private var mapActions", 1
        )[0]
        self.assertNotIn(".overlay", layout)
        self.assertRegex(layout, r"Spacer\(minLength: 8\)\s+mapActions\s+selection")
        self.assertIn(".padding(.top, headerHeight)", layout)
        self.assertIn(".padding(.bottom, CGFloat(state.bottomClearance) + 12)", layout)

    def test_all_actions_are_siblings_in_the_spaced_vertical_rail(self):
        rail = CONTROLS.split("private var mapActions", 1)[-1].split("private var suggestions", 1)[0]
        self.assertIn("VStack(spacing: 8)", rail)
        self.assertEqual(
            ["zoom-in", "zoom-out", "heatmap", "zones", "location"],
            re.findall(r'action: "([^"]+)"', rail),
        )
        self.assertIn(".frame(maxWidth: .infinity, alignment: .trailing)", rail)
        self.assertNotIn("centeredZoom", CONTROLS)


if __name__ == "__main__":
    unittest.main()
