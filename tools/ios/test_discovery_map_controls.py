"""Protect the native map's single rail from separate centered overlays."""
from pathlib import Path
import re
import unittest


SOURCE_ROOT = Path(__file__).resolve().parents[2] / "iosXtool/CoffeePeek/Sources/CoffeePeek"
CONTROLS = (SOURCE_ROOT / "DiscoveryMapControls.swift").read_text()


class DiscoveryMapControlsTests(unittest.TestCase):
    def test_zoom_heatmap_and_other_actions_share_one_rail(self):
        rail = CONTROLS.split("private var mapActions: some View {", 1)[1]
        rail = rail.split("private var suggestions:", 1)[0]
        actions = ["zoom-in", "zoom-out", "heatmap", "zones", "location"]
        action_pattern = r'action: "(' + "|".join(actions) + r')"'

        # Keep the heatmap in the same measured stack as zoom, with one entry per
        # action. Previously a centered overlay independently positioned zoom
        # and covered the heatmap when selected-shop content raised its rail.
        self.assertIn("VStack(spacing: 8)", rail)
        self.assertEqual(re.findall(action_pattern, rail), actions)
        self.assertEqual(re.findall(action_pattern, CONTROLS), actions)
        self.assertNotIn(".offset(", rail)
        self.assertNotIn(".position(", rail)

    def test_selection_follows_the_rail_in_the_same_layout(self):
        screen = (SOURCE_ROOT / "DiscoveryNativeScreen.swift").read_text(encoding="utf-8")
        self.assertIn("if state.mapExpanded { expandedMap.transition(", screen)
        self.assertIn("DiscoveryMapControls(state: state, actions: actions, headerHeight: headerHeight)", screen)
        body = CONTROLS.split("var body: some View {", 1)[1]
        body = body.split("private var mapActions:", 1)[0]
        self.assertRegex(body, r"Spacer\(minLength: 8\)\s+mapActions\s+selection")
        self.assertNotIn(".overlay", body)
        self.assertIn(".padding(.top, headerHeight)", body)
        # The expanded map hides the tab bar, so the rail clears only the home indicator.
        self.assertIn(".padding(.bottom, max(16, windowBottomSafeInset + 12))", body)


if __name__ == "__main__":
    unittest.main()
