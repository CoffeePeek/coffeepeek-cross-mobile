#!/usr/bin/env python3
"""Turns downloaded OpenFreeMap tiles of Minsk into the offline map bundled with Sandbox.

Input directory: tiles/{z}_{x}_{y}.pbf (plain or gzip), style/{light,dark}.json from
https://tiles.openfreemap.org/styles/{positron,dark}. Output: tiles/{z}/{x}/{y}.pbf, light.json, dark.json.
Only layers and attributes that the two styles read are kept. Tiles stay plain: MapLibre reads an asset as a whole
and does not unzip it, so neither PMTiles nor gzip works there, and the APK compresses the files anyway. Usage: build_map_extract.py INPUT OUTPUT
"""
import gzip
import json
import pathlib
import sys

ASSETS = "asset://sandbox-map"
GLYPHS = {0, 1, 4, 32}  # Bundled ranges of 256 characters; a tile with any other character is never drawn.
SUBWAY = {"poi"}  # The app adds its own subway layer on top of the style.


def varint(value):
    out = bytearray()
    while value > 127:
        out.append(value & 127 | 128)
        value >>= 7
    out.append(value)
    return bytes(out)


def read_varint(data, at):
    shift = value = 0
    while True:
        byte = data[at]
        at += 1
        value |= (byte & 127) << shift
        if byte < 128:
            return value, at
        shift += 7


def fields(data):
    at = 0
    while at < len(data):
        start = at
        key, at = read_varint(data, at)
        kind = key & 7
        if kind == 0:
            value, at = read_varint(data, at)
        elif kind == 2:
            size, at = read_varint(data, at)
            value, at = data[at:at + size], at + size
        else:
            value, at = None, at + {1: 8, 5: 4}[kind]
        yield key >> 3, value, data[start:at]


def block(number, payload):
    return varint(number << 3 | 2) + varint(len(payload)) + payload


def printable(raw):
    """A string value without characters that have no bundled glyph; None when nothing is left."""
    number, value, _ = next(fields(raw))
    if number != 1:
        return raw
    text = "".join(char for char in value.decode() if ord(char) >> 8 in GLYPHS).strip()
    return block(1, text.encode()) if text else None


def slim_feature(raw, keys, values, wanted, out_keys, out_values, subway_only):
    parts, tags = [], []
    for number, value, whole in fields(raw):
        if number != 2:
            parts.append(whole)
            continue
        numbers, at = [], 0
        while at < len(value):
            item, at = read_varint(value, at)
            numbers.append(item)
        tags = [(keys[k], values[v]) for k, v in zip(numbers[::2], numbers[1::2])]
    if subway_only and ("subclass", block(1, b"subway")) not in tags:
        return None
    packed = b"".join(varint(out_keys.setdefault(k, len(out_keys))) + varint(out_values.setdefault(v, len(out_values)))
                      for k, v in tags if k in wanted and v is not None)
    return b"".join(parts) + (block(2, packed) if packed else b"")


def slim_layer(raw, layers, wanted):
    parsed = list(fields(raw))
    name = next(value for number, value, _ in parsed if number == 1).decode()
    if name not in layers:
        return b""
    keys = [value.decode() for number, value, _ in parsed if number == 3]
    values = [printable(value) for number, value, _ in parsed if number == 4]
    out_keys, out_values, body = {}, {}, b""
    for number, value, _ in parsed:
        if number == 2:
            feature = slim_feature(value, keys, values, wanted, out_keys, out_values, name in SUBWAY)
            body += block(2, feature) if feature is not None else b""
    kept = b"".join(whole for number, _, whole in parsed if number not in (2, 3, 4))
    tables = b"".join(block(3, k.encode()) for k in out_keys) + b"".join(block(4, v) for v in out_values)
    return block(3, kept + body + tables) if body else b""


def attributes(node, found):
    """Attribute names read by filters and expressions, both the old and the new filter syntax."""
    if isinstance(node, dict):
        for value in node.values():
            attributes(value, found)
    elif isinstance(node, list):
        if len(node) > 1 and isinstance(node[0], str) and isinstance(node[1], str):
            found.add(node[1])
        for value in node:
            attributes(value, found)


def main(source, target):
    styles = {name: json.loads((source / "style" / f"{name}.json").read_text()) for name in ("light", "dark")}
    layers, wanted = set(SUBWAY), {"name", "subclass"}
    for name, style in styles.items():
        style["sources"] = {"openmaptiles": {"type": "vector", "tiles": [ASSETS + "/tiles/{z}/{x}/{y}.pbf"],
            "minzoom": 0, "maxzoom": 14, "attribution": "OpenFreeMap © OpenMapTiles © OpenStreetMap"}}
        style["sprite"], style["glyphs"] = f"{ASSETS}/sprite", ASSETS + "/fonts/{fontstack}/{range}.pbf"
        layers |= {layer["source-layer"] for layer in style["layers"] if "source-layer" in layer}
        attributes(style["layers"], wanted)
        (target / f"{name}.json").write_text(json.dumps(style, ensure_ascii=False, separators=(",", ":")) + "\n")
    size = 0
    for path in (source / "tiles").glob("*.pbf"):
        raw = path.read_bytes()
        raw = gzip.decompress(raw) if raw[:2] == b"\x1f\x8b" else raw
        slim = b"".join(slim_layer(value, layers, wanted) for number, value, _ in fields(raw) if number == 3)
        output = (target / "tiles").joinpath(*path.stem.split("_")).with_suffix(".pbf")
        output.parent.mkdir(parents=True, exist_ok=True)
        size += output.write_bytes(slim)
    print(f"{size / 1e6:.1f} MB, attributes: {sorted(wanted)}")


if __name__ == "__main__":
    main(pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2]))
