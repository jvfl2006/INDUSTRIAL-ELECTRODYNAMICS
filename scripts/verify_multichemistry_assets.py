"""Preflight source and packaged geometry validation; no model-render claim."""
import json, pathlib, sys, zipfile
ROOT = pathlib.Path(__file__).resolve().parents[1]
NAMESPACE = "industrialelectrodynamics"
CHEMISTRIES = ("li_ion", "nmc", "lfp", "lto", "nicd", "nimh", "sodium_ion")
SIZES = ("compact", "commercial", "industrial", "stationary", "high_capacity", "central")
ids = {f"cell_battery_{c}_{s}" for c in CHEMISTRIES for s in SIZES}
data = json.loads((ROOT / "gradle/large_equipment_geometry.json").read_text())
packs = {x["id"]: x for x in data if x["id"].startswith("cell_battery_")}
assert set(packs) == ids, set(packs) ^ ids
lead = {x["id"]: x for x in data if x["id"].startswith("lead_battery_")}
java = ROOT / "src/main/java/io/github/jvfl2006/industrialelectrodynamics"
for id_, pack in packs.items():
    size = next(s for s in SIZES if id_.endswith("_" + s))
    template = lead["lead_battery_" + size]
    assert pack["ports"] == template["ports"], id_
    assert all(pack[k] == template[k] for k in ("w", "h", "d")), id_
    assert pack["battery"] and pack["generatedMaster"] and pack["openDetails"], id_
    for box in pack["boxes"] + pack["openDetails"]:
        assert all(0 <= box[i] < box[i+3] <= pack[d]*16 for i,d in enumerate(("w","h","d"))), (id_,box)
    for file in ("LabKind.java","LargeEquipmentLayout.java","CreativeCatalog.java"):
        assert f'"{id_}"' in (java/file).read_text(), (id_,file)
    for locale in ("en_us","pt_br"):
        lang=json.loads((ROOT/f"src/main/resources/assets/{NAMESPACE}/lang/{locale}.json").read_text())
        assert f"block.{NAMESPACE}.{id_}" in lang, (id_,locale)
print("42 battery enclosure definitions and registrations verified.")
if len(sys.argv)>1:
    jar=pathlib.Path(sys.argv[1])
    with zipfile.ZipFile(jar) as z:
        names=set(z.namelist())
        asset=f"assets/{NAMESPACE}/"
        for id_ in ids:
            for file in (f"blockstates/{id_}.json",f"models/item/{id_}.json",f"models/block/large_equipment/{id_}/0.json",f"models/block/large_equipment/{id_}/0_open.json",f"models/block/large_equipment/{id_}/0_sealed_rev.json",f"models/block/large_equipment/{id_}/0_open_rev.json"):
                assert asset+file in names, file
            loot=json.loads(z.read(f"data/{NAMESPACE}/loot_tables/blocks/{id_}.json"))
            assert "IEDCellPack" in json.dumps(loot), id_
        for item in tuple(f"sealed_cell_{c}" for c in CHEMISTRIES)+("cell_bms_module","cell_insulation_stock","cell_support_stock"):
            model=json.loads(z.read(asset+f"models/item/{item}.json"))
            assert model.get("elements"), item
        for rating in ("bench","industrial"):
            for file in (f"blockstates/cell_charger_{rating}.json",f"models/item/cell_charger_{rating}.json",f"models/block/cell_charger_{rating}.json"):
                assert asset+file in names, file
        prefix="io/github/jvfl2006/industrialelectrodynamics/"
        for cls in ("EmbeddedCellPackDevice","CellPackScreen","CellChargerModel","CellChargerScreen","EmbeddedLightningPulseWire","LightningEarthPath","battery/CellPackPerformance","battery/CellPackThermal","battery/CellPackBms"):
            assert prefix+cls+".class" in names, cls
        assert not any(n.startswith("org/patryk3211/powergrid/") and n.endswith(".class") for n in names)
    print("Packaged battery resources and native classes verified.")
