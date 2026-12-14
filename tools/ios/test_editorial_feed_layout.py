"""Protect the native landing rail without changing the catalog or detail screen."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
SCREEN = (ROOT / "iosXtool/CoffeePeek/Sources/CoffeePeek/DiscoveryNativeScreen.swift").read_text()


class EditorialLayoutTests(unittest.TestCase):
    def test_landing_rail_shows_the_whole_feed_and_routes_by_slug(self):
        landing = SCREEN.split("private var landingContent:", 1)[1].split("private func", 1)[0]
        self.assertIn("EditorialCollectionsFeed(state: editorial", landing)
        feed = SCREEN.split("struct EditorialCollectionsFeed:", 1)[1].split("private struct EditorialCardsLayout", 1)[0]
        self.assertIn("ScrollView(.horizontal)", feed)
        self.assertIn(r"ForEach(state.collections, id: \.slug)", feed)
        self.assertIn('actions.call("editorial-all")', feed)
        self.assertIn('action: "editorial-open"', feed)
        self.assertIn("actions.call(action, item.slug)", feed)
        self.assertIn("cardWidth: CGFloat = 216", feed)
        self.assertIn("cardRatio: CGFloat = 1.25", feed)
        self.assertIn("aspectRatio: cardRatio", feed)
        self.assertIn(".frame(width: cardWidth)", feed)

    def test_catalog_scrolls_vertically_and_detail_keeps_its_hero(self):
        catalog = SCREEN.split("struct EditorialCollectionsNativeScreen:", 1)[1].split("#Preview", 1)[0]
        self.assertIn("ScrollView {", catalog)
        self.assertNotIn("ScrollView(.horizontal)", catalog)
        self.assertIn("EditorialCardsLayout(minimumWidth: minimumWidth)", catalog)
        self.assertIn("state.collections.enumerated()", catalog)
        self.assertIn("aspectRatio: 1.5, prominent: true", catalog)
