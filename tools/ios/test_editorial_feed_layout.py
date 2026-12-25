"""Protect the native landing rail and the independent catalog and detail layouts."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
SCREEN = (ROOT / "iosXtool/CoffeePeek/Sources/CoffeePeek/DiscoveryNativeScreen.swift").read_text(encoding="utf-8")


class EditorialLayoutTests(unittest.TestCase):
    def test_landing_rail_shows_the_whole_feed_and_routes_by_slug(self):
        landing = SCREEN.split("private var landingContent:", 1)[1].split("private func", 1)[0]
        self.assertIn("EditorialCollectionsFeed(state: editorial", landing)
        feed = SCREEN.split("struct EditorialCollectionsFeed:", 1)[1].split("struct EditorialCollectionsNativeScreen:", 1)[0]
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
        self.assertIn("LazyVStack(spacing: 12)", catalog)
        self.assertNotIn("EditorialCardsLayout", catalog)
        self.assertIn("state.collections.enumerated()", catalog)
        self.assertIn("aspectRatio: 1.5, prominent: true", catalog)

    def test_profile_and_featured_keep_photo_cards_while_the_library_uses_compact_rows(self):
        sources = ROOT / "iosXtool/CoffeePeek/Sources/CoffeePeek"
        workspace = (sources / "CollectionsWorkspaceScreen.swift").read_text(encoding="utf-8")
        owner_and_featured = workspace.split("private var owner: some View", 1)[1].split("private var publicCollection:", 1)[0]
        self.assertIn(r"ForEach(state.lists, id: \.id)", owner_and_featured)
        self.assertIn("model.workspace.openCollection(id: item.id)", owner_and_featured)
        self.assertIn("model.workspace.openCollection(id: id)", owner_and_featured)
        self.assertNotIn("LazyVGrid", owner_and_featured)
        library = (sources / "CollectionsLibraryScreen.swift").read_text(encoding="utf-8")
        self.assertIn("LazyVStack(spacing: 0)", library)
        self.assertNotIn("CoffeePeekCollectionCard", library)
        self.assertNotIn("LazyVGrid", library)
        card = (sources / "CollectionEditorContent.swift").read_text(encoding="utf-8")
        self.assertIn("coffeePeekCollectionPhotoRatio: CGFloat = 3.0 / 2.0", card)
        self.assertIn("aspectRatio ?? coffeePeekCollectionPhotoRatio", card)
