#!/usr/bin/env python3
"""Zero-dependency static audit for IED-ICS 1.20.1 assets and localization.

Does not claim in-game render or shader acceptance, only checks JSON/model/
registry resource consistency before Forge compilation and packaging.
"""
from __future__ import annotations

import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
NS = "industrialelectrodynamics"
RES = ROOT / "src" / "main" / "resources"
ASSETS = RES / "assets" / NS
DATA = RES / "data" / NS
INSTRUMENTS = (
    "ics_monitor", "ics_gauge", "ics_indicator", "ics_numitron",
    "ics_graph", "ics_button", "ics_radio", "ics_matrix",
)
BLOCKS = (*INSTRUMENTS, "ics_data_cable")


def load(path: Path):
    if not path.is_file():
        raise AssertionError(f"Missing resource: {path.relative_to(ROOT)}")
    try:
        return json.loads(path.read_text(encoding="utf-8"))
    except (UnicodeDecodeError, json.JSONDecodeError) as e:
        raise AssertionError(f"Invalid JSON: {path}: {e}") from e


def validate_model(path: Path):
    data = load(path)
    if "parent" not in data:
        raise AssertionError(f"Missing model parent in {path}")
    textures = data.get("textures", {})
    for element in data.get("elements", []):
        start, stop = element["from"], element["to"]
        if len(start) != 3 or len(stop) != 3 or any(
            not 0 <= float(start[i]) < float(stop[i]) <= 16 for i in range(3)
        ):
            raise AssertionError(f"Out-of-bounds model element in {path}")
        for face in element.get("faces", {}).values():
            name = face.get("texture", "")
            if not name.startswith("#") or name[1:] not in textures:
                raise AssertionError(f"Undefined model texture {name} in {path}")


def main():
    for name in BLOCKS:
        block = ASSETS / "blockstates" / f"{name}.json"
        state = load(block)
        if not ("variants" in state or "multipart" in state):
            raise AssertionError(f"Missing blockstate variants: {block}")
        model = ASSETS / "models" / "block" / f"{name}.json"
        if name != "ics_data_cable":
            validate_model(model)
        validate_model(ASSETS / "models" / "item" / f"{name}.json")
        load(DATA / "loot_tables" / "blocks" / f"{name}.json")
        recipe_path = DATA / "recipes" / f"{name}.json"
        if name in INSTRUMENTS:
            if recipe_path.exists():
                raise AssertionError(f"Retired instrument still craftable: {name}")
            continue
        recipe = load(recipe_path)
        if recipe.get("type") != "minecraft:crafting_shaped":
            raise AssertionError(f"No survival crafting recipe: {name}")
        if recipe.get("result", {}).get("item") != f"{NS}:{name}":
            raise AssertionError(f"Wrong recipe result: {name}")
    for side in ("hub", "north", "south", "east", "west", "up", "down"):
        validate_model(ASSETS / "models" / "block" / f"ics_data_cable_{side}.json")

    en = load(ASSETS / "lang" / "en_us.json")
    pt = load(ASSETS / "lang" / "pt_br.json")
    monitored = lambda key: key.startswith("ied.ics.") or key.startswith(
        f"block.{NS}.ics_"
    )
    en_keys = {key for key in en if monitored(key)}
    pt_keys = {key for key in pt if monitored(key)}
    if en_keys != pt_keys:
        raise AssertionError(
            f"ICS locale keys out of sync. Missing pt={sorted(en_keys-pt_keys)}; "
            f"missing en={sorted(pt_keys-en_keys)}"
        )
    for name in BLOCKS:
        if f"block.{NS}.{name}" not in en_keys:
            raise AssertionError(f"Missing translated block name: {name}")
    print(
        f"ICS static asset check passed: {len(BLOCKS)} blocks, "
        f"{len(en_keys)} bilingual keys, retired recipe absence, models and loot tables."
    )


if __name__ == "__main__":
    main()
