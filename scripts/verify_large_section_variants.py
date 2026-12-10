"""Validate one-model dispatch for every game equipment section state."""
import json
import pathlib
import sys
import zipfile

ROOT = pathlib.Path(__file__).resolve().parents[1]
NS = "industrialelectrodynamics"
ASSET = f"assets/{NS}/"
LAYOUTS = json.loads((ROOT / "gradle/large_equipment_geometry.json").read_text())
LAYOUTS += json.loads((ROOT / "gradle/classified_grid_variants.json").read_text())
DIRECTIONS = ("north", "east", "south", "west")
VISUAL = ((True, False, ""), (True, True, "_sealed_rev"),
          (False, False, "_open"), (False, True, "_open_rev"))

def check(jar):
    with zipfile.ZipFile(jar) as z:
        names = set(z.namelist())
        empty = f"{NS}:block/large_equipment/unused_section"
        empty_path = ASSET + "models/block/large_equipment/unused_section.json"
        assert json.loads(z.read(empty_path))["elements"] == []
        valid_count = 0
        for k in LAYOUTS:
            cells = k["w"] * k["h"] * k["d"]
            if cells <= 1:
                continue
            battery = bool(k.get("battery"))
            max_cell = 15 if cells <= 16 else 63 if cells <= 64 else 111 if cells <= 112 else 323
            path = ASSET + f"blockstates/{k['id']}_large_section.json"
            state = json.loads(z.read(path))
            assert set(state) == {"variants"}, path
            variants = state["variants"]
            expected = {}
            for i in range(1, cells):
                for rotation, facing in enumerate(DIRECTIONS):
                    for sealed, reversed_, suffix in VISUAL if battery else ((True, False, ""),):
                        key = f"cell={i},facing={facing}"
                        if battery:
                            key += f",sealed={str(sealed).lower()},reversed={str(reversed_).lower()}"
                        model = f"block/large_equipment/{k['id']}/{i}{suffix}"
                        assert ASSET + "models/" + model + ".json" in names, model
                        expected[key] = {"model": NS + ":" + model, "y": rotation * 90}
                        valid_count += 1
            for i in range(cells, max_cell + 1):
                expected[f"cell={i}"] = {"model": empty}
            assert variants == expected, path
        print(f"{valid_count} occupied section variants verified; unused states share one empty model.")

if __name__ == "__main__":
    check(sys.argv[1])
