"""Check local Markdown links in the changed documents."""
from pathlib import Path
import re
import sys
from urllib.parse import unquote


def invalid_links(root, files):
    errors = []
    for document in files:
        source = root / document
        if source.suffix == ".md" and source.is_file():
            errors.extend(check_document(root, source))
    return errors


def check_document(root, source):
    errors = []
    text = re.sub(r"```.*?```", "", source.read_text(encoding="utf-8"), flags=re.S)
    for target in re.findall(r"\]\(([^)\s]+)\)", text):
        value = unquote(target.strip("<>"))
        if value.startswith(("#", "http:", "https:", "mailto:", "codex:", "plugin:")):
            continue
        value = re.sub(r":\d+$", "", value.split("#")[0])
        destination = Path(value) if value.startswith("/") else source.parent / value
        if value and not destination.exists():
            errors.append(f"{source.relative_to(root)}: missing link {target}")
    return errors


if __name__ == "__main__":
    errors = invalid_links(Path.cwd(), sys.argv[1:])
    print("\n".join(errors) if errors else "Local document paths verified")
    sys.exit(bool(errors))
