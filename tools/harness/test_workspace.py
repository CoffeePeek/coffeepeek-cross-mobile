from pathlib import Path
import subprocess
import tempfile
import unittest

from checks import create_plan
from workspace import HarnessError, Repository, parse_changes


class GitFixture(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        self.root = Path(temporary.name) / "checkout"
        self.root.mkdir()
        self.git("init", "-b", "codex/migration-test")
        self.git("config", "user.name", "Harness fixture")
        self.git("config", "user.email", "fixture@example.invalid")
        self.git("config", "core.hooksPath", str(self.root / "empty-hooks"))
        self.git("config", "commit.gpgsign", "false")
        self.put(".gitignore", ".coffeepeek-harness/\n")
        self.put("iosApp/Configuration/Shared.xcconfig", "MARKETING_VERSION = 2.1.0\nBUILD_NUMBER_OFFSET = 1100\n")
        self.commit()
        self.repo = Repository(self.root)
        self.repo.bind(self.root)

    def git(self, *args):
        return subprocess.check_output(["git", *args], cwd=self.root, stderr=subprocess.DEVNULL).decode().strip()

    def put(self, path, text="fixture"):
        target = self.root / path
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(text)
        return target

    def commit(self):
        self.git("add", ".")
        self.git("commit", "-m", "Fixture change")
        return self.git("rev-parse", "HEAD")


class WorkspaceTest(GitFixture):
    def test_unavailable_ide_is_explicit_not_a_pass(self):
        result = self.repo.identity()
        self.assertEqual("unverified", result["ide"])
        self.assertEqual(self.git("rev-parse", "HEAD"), result["head"])

    def test_other_checkout_or_ide_is_rejected(self):
        with self.assertRaises(HarnessError):
            self.repo.identity(self.root.parent)
        with self.assertRaises(HarnessError):
            self.repo.identity(ide_project=str(self.root.parent))

    def test_binding_follows_shared_git_config_into_another_worktree(self):
        other = self.root.parent / "other"
        self.git("worktree", "add", "-b", "codex/migration-other", str(other))
        with self.assertRaisesRegex(HarnessError, "Wrong working copy"):
            Repository(other).identity()

    def test_snapshot_includes_staged_unstaged_untracked_and_both_rename_paths(self):
        self.put("old name.kt")
        self.commit()
        self.git("mv", "old name.kt", "new name.kt")
        self.put("new name.kt", "modified")
        self.put("untracked.kt")
        files = self.repo.changed("HEAD")[1]
        self.assertIn("old name.kt", files)
        self.assertIn("new name.kt", files)
        self.assertIn("untracked.kt", files)

    def test_rename_parser_retains_old_module_even_when_git_recognizes_move(self):
        self.assertEqual({"feature/a/File.kt", "feature/b/File.kt"},
                         parse_changes(["R100", "feature/a/File.kt", "feature/b/File.kt", ""]))

    def test_source_edit_invalidates_snapshot_fingerprint(self):
        self.put("example.md", "first")
        before = create_plan(self.repo, "HEAD")
        self.put("example.md", "second")
        self.assertNotEqual(before["fingerprint"], create_plan(self.repo, "HEAD")["fingerprint"])

    def test_unbound_checkout_requires_intent(self):
        self.git("config", "--unset", "coffeepeek.harness.workspace")
        with self.assertRaisesRegex(HarnessError, "unbound"):
            self.repo.identity()

    def test_explicit_expected_branch_detects_wrong_task_branch(self):
        with self.assertRaisesRegex(HarnessError, "Wrong branch"):
            self.repo.identity(expected_branch="codex/migration-another-task")


if __name__ == "__main__":
    unittest.main()
