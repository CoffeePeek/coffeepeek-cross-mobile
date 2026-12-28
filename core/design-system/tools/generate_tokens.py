#!/usr/bin/env python3
"""Generate the Kotlin and Swift token files from core/design-system/tokens.json.

tokens.json is a copy of coffee-peek/src/design-system/tokens.json from the web repository.
Change values there, copy the file here, then run this script. Pass --check to fail on drift.
"""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
SOURCE = ROOT / "core/design-system/tokens.json"
KOTLIN = ROOT / "core/design-system/src/commonMain/kotlin/com/coffeepeek/core/designsystem/theme/CoffeePeekTokens.kt"
SWIFT = ROOT / "iosXtool/CoffeePeek/Sources/CoffeePeek/CoffeePeekTokens.swift"
HEADER = "// Generated from core/design-system/tokens.json by core/design-system/tools/generate_tokens.py. Do not edit."
RADII = ("badge", "photo", "block", "card")
SIZES = ("control", "touchTarget", "touchTargetAndroid")


def argb(color: str) -> str:
    """#RRGGBB or #RRGGBBAA to 0xAARRGGBB."""
    digits = color.removeprefix("#")
    return f"0x{digits[6:] or 'FF'}{digits[:6]}".upper().replace("0X", "0x")


def kotlin(tokens: dict) -> str:
    lines = [HEADER, "package com.coffeepeek.core.designsystem.theme", "",
             "import androidx.compose.ui.graphics.Color", "import androidx.compose.ui.unit.dp", "",
             "/** Size and line height in sp, weight as a CSS number. */",
             "data class CoffeePeekTextToken(val size: Int, val lineHeight: Int, val weight: Int)", "",
             "/** One set of values for the site, Android and iOS. */", "object CoffeePeekTokens {",
             f'    const val NAME = "{tokens["name"]}"', ""]
    for theme in ("light", "dark"):
        lines.append(f"    object {theme.capitalize()} {{")
        lines += [f"        val {role} = Color({argb(color)})" for role, color in tokens["themes"][theme].items()]
        lines += ["    }", ""]
    lines.append("    object Text {")
    lines += [f"        val {role} = CoffeePeekTextToken({t['size']}, {t['lineHeight']}, {t['weight']})"
              for role, t in tokens["text"].items()]
    lines += ["    }", ""]
    lines += [f"    val spacing{step} = {value}.dp" for step, value in tokens["spacing"].items()] + [""]
    lines += [f"    val radius{name.capitalize()} = {tokens['radius'][name]}.dp" for name in RADII] + [""]
    lines += [f"    val {name} = {tokens['size'][name]}.dp" for name in SIZES]
    return "\n".join(lines + ["}", ""])


def swift(tokens: dict) -> str:
    themes = tokens["themes"]
    lines = [HEADER, "import CoreGraphics", "",
             "/// One set of values for the site, Android and iOS. Colors are 0xAARRGGBB.",
             "enum CoffeePeekTokens {",
             "    typealias ColorPair = (light: UInt32, dark: UInt32)",
             "    typealias TextToken = (size: CGFloat, lineHeight: CGFloat, weight: Int)", "",
             f'    static let name = "{tokens["name"]}"', "", "    enum Colors {"]
    lines += [f"        static let {role}: ColorPair = ({argb(themes['light'][role])}, {argb(themes['dark'][role])})"
              for role in themes["light"]]
    lines += ["    }", "", "    enum Text {"]
    lines += [f"        static let {role}: TextToken = ({t['size']}, {t['lineHeight']}, {t['weight']})"
              for role, t in tokens["text"].items()]
    lines += ["    }", ""]
    lines += [f"    static let spacing{step}: CGFloat = {value}" for step, value in tokens["spacing"].items()] + [""]
    lines += [f"    static let radius{name.capitalize()}: CGFloat = {tokens['radius'][name]}" for name in RADII] + [""]
    lines += [f"    static let {name}: CGFloat = {tokens['size'][name]}" for name in SIZES[:2]]
    return "\n".join(lines + ["}", ""])


def main() -> int:
    tokens = json.loads(SOURCE.read_text(encoding="utf-8"))
    stale = [(path, text) for path, text in ((KOTLIN, kotlin(tokens)), (SWIFT, swift(tokens)))
             if not path.exists() or path.read_text(encoding="utf-8") != text]
    if "--check" in sys.argv:
        for path, _ in stale:
            print(f"{path.relative_to(ROOT)} is out of date: run core/design-system/tools/generate_tokens.py")
        return 1 if stale else 0
    for path, text in stale:
        path.write_text(text, encoding="utf-8")
        print(f"Wrote {path.relative_to(ROOT)}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
