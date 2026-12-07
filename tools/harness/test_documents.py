from documents import invalid_links
from test_workspace import GitFixture


class DocumentPathsTest(GitFixture):
    def test_local_missing_target_fails_but_urls_and_fenced_examples_do_not(self):
        self.put("docs/example.md", "[missing](other.md)\n[web](https://example.invalid)\n```md\n[x](fake.md)\n```\n")
        errors = invalid_links(self.root, ["docs/example.md"])
        self.assertEqual(1, len(errors))
        self.assertIn("other.md", errors[0])

    def test_link_to_existing_file_and_anchor_passes(self):
        self.put("docs/target.md", "# Target")
        self.put("docs/example.md", "[target](target.md#target)")
        self.assertEqual([], invalid_links(self.root, ["docs/example.md"]))
