# Sandbox assets

Only the Sandbox build type packs this folder. Live Debug and Release never contain it.

## `sandbox-photos`

Stock photos from Unsplash under the [Unsplash License](https://unsplash.com/license) (free to use and modify, no
attribution required), downloaded on 2026-12-28 and resized to 1080 px. They show no recognisable people and are not photos
of the cafés that CoffeePeek lists. Source page: `https://unsplash.com/photos/<id>`.

| File | Id | File | Id |
| --- | --- | --- | --- |
| cafe-bar | Kwdp-0pok-I | cafe-loft | gJ4tF7kiJl4 |
| cafe-gallery | 6lpikFFzyd4 | drink-cappuccino | GiV5Zv5WEZg |
| cafe-wood | yr9l_xQPDL0 | drink-flat-white | mgQ2L_PyC84 |
| cafe-sun | 8BilbJReBqc | drink-latte | Ho7qThXdLag |
| cafe-counter | AYdJM-HiSUM | drink-filter | qA02F8NIk5U |
| cafe-plants | qoPAjwEiUmg | drink-v60 | c-wdaPOmtLQ |
| cafe-green-wall | m5D5dHWHfSk | home-brew | 1MgOAdrulKk |
| cafe-hall | G8uNOmgSR3U | roastery | 4DnLpTVy13s |

`avatar-*.webp` and `coffee-bag.webp` are CoffeePeek's own 3D renders from the website (`public/images/call/3d`).

## `sandbox-map`

The map of the real app (OpenFreeMap styles `positron` and `dark`), cut to Minsk so that Sandbox works without a network:
zoom 0–13 for the city and 14 for the centre. Data © OpenStreetMap contributors (ODbL), schema © OpenMapTiles, tiles
OpenFreeMap, planet build `20261220_080001`; Noto Sans glyphs under the SIL Open Font License 1.1.

`tiles`, `light.json` and `dark.json` are produced by `tools/sandbox/build_map_extract.py` from downloaded tiles; the
fonts and `sprite@2x.*` are unchanged copies from `tiles.openfreemap.org`.
