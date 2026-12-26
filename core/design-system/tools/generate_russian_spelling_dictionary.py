#!/usr/bin/env python3
"""Generate the Android spelling assets from the KOI8-R output of unmunch."""

import argparse
import gzip
import re
from pathlib import Path


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("forms", type=Path, help="KOI8-R word forms from Hunspell unmunch")
    parser.add_argument("output", type=Path, help="Directory for generated UTF-8 gzip assets")
    args = parser.parse_args()

    russian_word = re.compile(r"[а-я]+(?:-[а-я]+)*\Z")
    buckets = {chr(codepoint): set() for codepoint in range(ord("а"), ord("я") + 1)}
    for form in args.forms.read_text(encoding="koi8-r").splitlines():
        word = form.lower().replace("ё", "е")
        if russian_word.fullmatch(word):
            buckets[word[0]].add(word)

    args.output.mkdir(parents=True, exist_ok=True)
    for initial, words in buckets.items():
        text = "".join(word + "\n" for word in sorted(words))
        with (args.output / f"{ord(initial)}.txt.gz").open("wb") as target:
            target.write(gzip.compress(text.encode("utf-8"), mtime=0))


if __name__ == "__main__":
    main()
