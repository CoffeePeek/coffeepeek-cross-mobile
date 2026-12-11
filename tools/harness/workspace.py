"""Read-only Git identity and change snapshots; binding is an explicit local action."""
import hashlib
import json
from pathlib import Path
import subprocess


class HarnessError(Exception):
    pass


def command(argv, root, timeout=60):
    try:
        result = subprocess.run(argv, cwd=root, capture_output=True, timeout=timeout)
    except (OSError, subprocess.TimeoutExpired) as error:
        raise HarnessError(f"Unable to run {argv[0]} ({type(error).__name__})") from None
    if result.returncode:
        raise HarnessError(f"{argv[0]} exited {result.returncode}; inspect credentials/configuration locally")
    return result.stdout.decode("utf-8", "surrogateescape")


class Repository:
    def __init__(self, path):
        self.root = Path(command(["git", "rev-parse", "--show-toplevel"], path).strip()).resolve()

    def git(self, *args):
        return command(["git", *args], self.root)

    def commit(self, ref="HEAD"):
        if not ref or ref.startswith("-"):
            raise HarnessError("Invalid revision")
        return self.git("rev-parse", "--verify", ref + "^{commit}").strip()

    def tracked_dirty(self):
        return bool(self.git("status", "--porcelain", "--untracked-files=no").strip())

    def branch(self):
        return self.git("rev-parse", "--abbrev-ref", "HEAD").strip()

    def binding(self):
        values = self.git("config", "--local", "--get-regexp", "^coffeepeek\\.harness\\.").splitlines()
        return dict(line.split(" ", 1) for line in values)

    def bound_root(self):
        try:
            return self.binding().get("coffeepeek.harness.workspace")
        except HarnessError:
            return None

    def bind(self, expected):
        if Path(expected).resolve() != self.root:
            raise HarnessError("Binding must name this checkout, not another worktree")
        self.git("config", "--local", "coffeepeek.harness.workspace", str(self.root))
        return self.identity(expected)

    def identity(self, expected=None, ide_project=None, expected_branch=None):
        expected = expected or self.bound_root()
        if not expected:
            raise HarnessError("Workspace unbound: use doctor --bind --expected-root PATH")
        if Path(expected).resolve() != self.root:
            raise HarnessError("Wrong working copy; expected " + str(Path(expected).resolve()))
        if ide_project and Path(ide_project).resolve() != self.root:
            raise HarnessError("IDE project and working copy differ")
        branch = self.branch()
        if expected_branch is not None and branch != expected_branch:
            raise HarnessError("Wrong branch; expected " + expected_branch)
        return {"root": str(self.root), "head": self.commit(), "branch": branch,
                "ide": "caller-observed" if ide_project else "unverified", "ide_project": ide_project,
                "tracked_dirty": self.tracked_dirty(), "status": self.git("status", "--porcelain")}

    def changed(self, base):
        before = self.commit(base)
        names = self.git("diff", "--name-status", "-z", "--find-renames", before, "--").split("\0")
        files = parse_changes(names)
        files.update(self.git("ls-files", "--others", "--exclude-standard", "-z").split("\0"))
        return before, sorted(path for path in files if path)


def parse_changes(parts):
    files, index = set(), 0
    while index < len(parts) and parts[index]:
        count = 2 if parts[index][0] in "RC" else 1
        files.update(parts[index + 1:index + 1 + count])
        index += count + 1
    return files


def fingerprint(root, files):
    digest = hashlib.sha256()
    for relative in files:
        path = root / relative
        digest.update(relative.encode("utf-8", "surrogateescape") + b"\0")
        if path.is_symlink():
            digest.update(b"link:" + str(path.readlink()).encode())
        elif path.is_file():
            digest.update(b"file:" + path.read_bytes())
        else:
            digest.update(b"deleted")
    return digest.hexdigest()


def write_json(path, value):
    path = Path(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, ensure_ascii=True, indent=2) + "\n", encoding="utf-8")


def read_json(path):
    try:
        return json.loads(Path(path).read_text(encoding="utf-8"))
    except (OSError, ValueError):
        raise HarnessError("Cannot read JSON: " + str(path)) from None
