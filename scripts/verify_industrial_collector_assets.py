"""Standalone source and asset preflight for the Industrial AC Collector 172.57."""
import json
from pathlib import Path

ROOT = Path("src/main/resources/assets/industrialelectrodynamics")
IDS = ["generator_ac_pickup_star_industrial", "generator_industrial_cabinet_base"]
IDS += [f"generator_industrial_outlet_{p}" for p in "abcn"]
en = json.loads((ROOT / "lang/en_us.json").read_text(encoding="utf-8"))
pt = json.loads((ROOT / "lang/pt_br.json").read_text(encoding="utf-8"))
for id in IDS:
    for suffix in ("blockstates", "models/item", "models/block"):
        path = ROOT / suffix / f"{id}.json"
        assert path.exists(), path
        j = json.loads(path.read_text(encoding="utf-8"))
        if suffix == "models/block":
            elements = j["elements"]
            assert 20 <= len(elements) <= 128, (id, len(elements))
            for e in elements:
                assert all(0 <= a < b <= 16 for a, b in zip(e["from"], e["to"])), (id, e)
                assert set(e["faces"]) == {"north", "south", "east", "west", "up", "down"}
                for f in e["faces"].values():
                    assert f["texture"][1:] in j["textures"], (id, f)
            for v in j["textures"].values():
                if v.startswith("industrialelectrodynamics:"):
                    relative = v.split(":",1)[1]
                    texture = ROOT / "textures" / (relative+".png")
                    # Shared Ateliê material PNGs are produced at build time by
                    # gradle/atelier.gradle, not checked into src/main/resources.
                    generated_atelier = relative.startswith("block/atelier/") and relative.rsplit("/",1)[-1] in {
                        "steel","panel","copper","ceramic","silver","vent","red","blue","green"
                    }
                    assert texture.exists() or generated_atelier, (id, v)
        elif suffix == "blockstates":
            assert len(j["variants"]) == (1 if id.endswith("cabinet_base") else 3), id
        elif suffix == "models/item":
            assert j["parent"] == f"industrialelectrodynamics:block/{id}", id
    for locale in (en, pt):
        for kind in ("block", "item"):
            assert locale.get(f"{kind}.industrialelectrodynamics.{id}"), (id,kind)
        assert len(locale.get(f"ied.catalog.{id}.description", "")) >= 20, (id, "description")
    loot = Path("src/main/resources/data/industrialelectrodynamics/loot_tables/blocks") / (id + ".json")
    assert loot.exists(), loot
    assert f"industrialelectrodynamics:{id}" in loot.read_text(encoding="utf-8")
manifest=json.loads(Path("gradle/educational_guide_manifest.json").read_text(encoding="utf-8"))
for id in IDS:
    assert manifest.get(id), (id, "missing guide manifest")
for locale in (en, pt):
    for label in ("purpose", "operation", "install", "configure", "principle", "caution"):
        assert len(locale.get(f"ied.education.guide.industrial_outlet.{label}", "")) > 12, label
assert len(json.loads((ROOT / "models/block/generator_industrial_outlet_a.json").read_text())["elements"]) > 35
print("IED_INDUSTRIAL_COLLECTOR_ASSETS_PASS: six segmented 3D blocks, four outlets, bilingual names, item/loot/blockstates")
