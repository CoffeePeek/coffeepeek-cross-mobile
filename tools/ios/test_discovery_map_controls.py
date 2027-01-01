"""Protect the native map's controls from overlapping the selected card."""
from pathlib import Path
import re
import unittest


SOURCE_ROOT = Path(__file__).resolve().parents[2] / "iosXtool/CoffeePeek/Sources/CoffeePeek"
CONTROLS = (SOURCE_ROOT / "DiscoveryMapControls.swift").read_text()


class DiscoveryMapControlsTests(unittest.TestCase):
    def test_location_is_the_only_map_control(self):
        rail = CONTROLS.split("private var mapActions: some View {", 1)[1]
        rail = rail.split("private var suggestions:", 1)[0]

        # Zones are always shown; zoom is a gesture and the heatmap was removed.
        self.assertEqual(re.findall(r'action: "([^"]+)"', rail), ["location"])
        self.assertNotRegex(CONTROLS, r'action: "(zoom-in|zoom-out|heatmap|zones)"')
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

    def test_quick_filters_stay_under_the_search_field(self):
        screen = (SOURCE_ROOT / "DiscoveryNativeScreen.swift").read_text(encoding="utf-8")
        header = screen.split("private var header: some View {", 1)[1].split("private func updateExposure", 1)[0]

        # Part of the measured header, so the suggestions and notices below it cannot cover the row.
        self.assertRegex(header, r"searchHeader\(expanded: state\.mapExpanded\)\s+if !state\.picker && !state\.roastersExpanded \{\s+chips")
        self.assertNotIn("DiscoveryQuickFilterRow", CONTROLS)


if __name__ == "__main__":
    unittest.main()
