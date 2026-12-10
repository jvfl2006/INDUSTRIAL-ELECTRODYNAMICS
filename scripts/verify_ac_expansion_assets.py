"""Source and packaged asset contract. Does not claim in-game rendering."""
import json, pathlib, sys, zipfile, re
root=pathlib.Path(__file__).resolve().parents[1]
ns="industrialelectrodynamics"
a=root/f"src/main/resources/assets/{ns}"
java=root/f"src/main/java/io/github/jvfl2006/{ns}"
layouts=json.loads((root/"gradle/advanced_converter_layouts.json").read_text())
ids={x["id"] for x in layouts}
assert len(layouts)==24 and len(ids)==24
assert sum(x.get("pulses")==12 for x in layouts)==4
fixed={"generator_ac_pickup_single","generator_ac_pickup_star","generator_ac_pickup_delta","mechanical_governor","sync_check_breaker_mv"}
fixed|={f"hvdc_station_{v}kv" for v in (69,138,230,500)}
fixed|={"hvdc_valve_module","hvdc_link_capacitor","hvdc_cooling_skid","hvdc_ac_bay","hvdc_dc_bay","hvdc_filter_module","hvdc_reactor_module","hvdc_converter_transformer"}
all_ids=ids|fixed
assert len(all_ids)==41
catalog="\n".join(line for line in (java/"CreativeCatalog.java").read_text().splitlines() if line.strip().startswith('family("'))
for id_ in all_ids:
    assert catalog.count('"'+id_+'"')==1,id_
    for locale in ("en_us","pt_br"):
        assert f"block.{ns}.{id_}" in json.loads((a/f"lang/{locale}.json").read_text()),(id_,locale)
for layout in layouts:
    assert 2<=layout["w"]*layout["h"]*layout["d"]<=72,layout
    assert layout["input"] in (2,3,6) and layout["output"] in (2,4),layout
    assert '"'+layout["id"]+'"' in (java/"ConverterKind.java").read_text(),layout
    assert '"'+layout["id"]+'"' in (java/"CabinetLayout.java").read_text(),layout
    assert layout["input"]==6 if layout.get("pulses")==12 else layout["input"]!=6
palette=(root/"gradle/atelier.gradle").read_text()
def check_model(model,name):
    assert model.get("elements"),name
    for box in model["elements"]:
        assert all(0<=x<y<=16.000001 for x,y in zip(box["from"],box["to"])),(name,box)
    for key,value in model.get("textures",{}).items():
        if value.startswith(ns+":block/atelier/"):
            assert re.search(r"\b"+re.escape(value.split("/")[-1])+r":\[",palette),(name,key,value)
for id_ in fixed:
    assert (a/f"blockstates/{id_}.json").is_file(),id_
    assert (a/f"models/item/{id_}.json").is_file(),id_
    if id_!="sync_check_breaker_mv":
        check_model(json.loads((a/f"models/block/{id_}.json").read_text()),id_)
    else:
        for i in range(4):
            check_model(json.loads((a/f"models/block/synchronizer/{i}.json").read_text()),id_)
uhv_ids={"uhv_core_pack","uhv_magnetic_volume","uhv_winding_extension","experimental_voltage_recorder","uhv_supervisor","uhv_tank_cladding","uhv_gantry_column","uhv_cooling_facade","uhv_service_deck","uhv_thermal_service","conversion_operations_console","substation_operations_console","lab_extended_terminal","lab_extended_junction","station_alarm_beacon","industrial_quality_recorder","uhv_access_ladder","uhv_guarded_catwalk","station_event_logger","experimental_supervisor","hv_industrial_supervisor","ehv_industrial_supervisor","converter_pause_module","three_phase_observation_panel"}
uhv_ids.add("uhv_voltage_divider")
for id_ in uhv_ids:
    assert catalog.count('"'+id_+'"')==1,id_
    for locale in ("en_us","pt_br"):
        strings=json.loads((a/f"lang/{locale}.json").read_text())
        assert strings.get(f"ied.catalog.{id_}.description"),(id_,locale)
    check_model(json.loads((a/f"models/block/{id_}.json").read_text()),id_)
    for path in (f"blockstates/{id_}.json",f"models/item/{id_}.json"):
        assert (a/path).is_file(),path
    for folder in ("recipes","loot_tables/blocks"):
        assert (root/f"src/main/resources/data/{ns}/{folder}/{id_}.json").is_file(),(folder,id_)
# Check every direction and alarm state, not only the default model.
horizontal = {"north": (0, 0), "east": (0, 90), "south": (0, 180), "west": (0, 270)}
directions = dict(horizontal, up=(270, 0), down=(90, 0))
def check_expansion_resources(read, packaged=False):
    checked_models = set()
    for id_ in sorted(uhv_ids):
        state_path = f"blockstates/{id_}.json"
        variants = json.loads(read(state_path))["variants"]
        if id_ == "uhv_voltage_divider":
            assert set(variants) == {f"facing={face},industrial_large={large}"
                                     for face in horizontal for large in ("false", "true")}
            for face, (_, y) in horizontal.items():
                assert variants[f"facing={face},industrial_large=false"] == {
                    "model": f"{ns}:block/{id_}", "y": y}
                assert variants[f"facing={face},industrial_large=true"] == {
                    "model": f"{ns}:block/large_equipment/{id_}/0", "y": y}
            item = json.loads(read(f"models/item/{id_}.json"))
            assert item["parent"] == f"{ns}:block/large_equipment/{id_}/inventory"
            if packaged:
                check_model(json.loads(read(f"models/block/large_equipment/{id_}/0.json")), id_)
                check_model(json.loads(read(f"models/block/large_equipment/{id_}/inventory.json")), id_)
            checked_models.add(id_)
            continue
        faces = directions if id_ in {"uhv_core_pack","uhv_magnetic_volume","uhv_winding_extension"} else horizontal
        modes = range(4) if id_ == "station_alarm_beacon" else (None,)
        expected = {f"facing={face}" + (f",mode={mode}" if mode is not None else "")
                    for face in faces for mode in modes}
        assert set(variants) == expected, (id_, set(variants) ^ expected)
        for face, (x, y) in faces.items():
            for mode in modes:
                key = f"facing={face}" + (f",mode={mode}" if mode is not None else "")
                variant = variants[key]
                model_id = id_ + (f"_{mode}" if mode else "")
                if id_ == "uhv_winding_extension":
                    model_id += "_mount"
                assert variant["model"] == f"{ns}:block/{model_id}", (id_, key, variant)
                assert (variant.get("x", 0), variant.get("y", 0)) == (x, y), (id_, key, variant)
                if model_id in checked_models:
                    continue
                checked_models.add(model_id)
                model = json.loads(read(f"models/block/{model_id}.json"))
                check_model(model, model_id)
                if id_ == "uhv_winding_extension":
                    # The dynamic coil draws all external winding surfaces. The
                    # baked mount must remain buried inside its ceramic volume.
                    assert all(all(5 <= x < y <= 11 for x, y in zip(box["from"], box["to"]))
                               for box in model["elements"]), model_id
                if packaged:
                    for texture in model.get("textures", {}).values():
                        if texture.startswith(ns + ":"):
                            read("textures/" + texture.split(":", 1)[1] + ".png")
        item = json.loads(read(f"models/item/{id_}.json"))
        assert item.get("parent") == f"{ns}:block/{id_}", (id_, item)
        if id_ == "uhv_winding_extension":
            preview = json.loads(read(f"models/block/{id_}.json"))
            check_model(preview, id_)
            assert len(preview["elements"]) > 1, "winding item needs a visible preview"
    for locale in ("en_us", "pt_br"):
        strings = json.loads(read(f"lang/{locale}.json"))
        for id_ in uhv_ids:
            for key in (f"block.{ns}.{id_}", f"item.{ns}.{id_}", f"ied.catalog.{id_}.description"):
                assert isinstance(strings.get(key), str) and strings[key].strip(), (locale, key)
        for label in ("unloaded","absent","empty","header","event","latest"):
            assert strings.get("ied.station_log."+label),(locale,label)
    print(f"Expansion orientation, model and language contracts: {len(checked_models)} models.")
check_expansion_resources(lambda path: (a/path).read_bytes())
# Compare authored access model boxes with the collision geometry and ensure
# only the ladder participates in vanilla climbing.
access_source=(java/"ServiceAccessBlock.java").read_text()
for access_id in ("uhv_access_ladder","uhv_guarded_catwalk"):
    match=re.search(r'case "'+access_id+r'" -> new double\[\]\[\]\{(.*?)\};',access_source)
    assert match, access_id
    boxes=[[float(v) for v in entry.split(",")] for entry in re.findall(r"\{([^{}]+)\}",match.group(1))]
    model=json.loads((a/f"models/block/{access_id}.json").read_text())
    assert boxes==[box["from"]+box["to"] for box in model["elements"]],access_id
climbable="data/minecraft/tags/blocks/climbable.json"
tag=json.loads((root/"src/main/resources"/climbable).read_text())
assert tag.get("replace") is False and tag["values"]==[ns+":uhv_access_ladder"]
print("41 AC item definitions, 24 cabinet layouts and 22 experimental expansion asset contracts checked.")
if len(sys.argv)>1:
    with zipfile.ZipFile(sys.argv[1]) as z:
        names=set(z.namelist())
        prefix=f"assets/{ns}/"
        check_expansion_resources(lambda path: z.read(prefix+path), packaged=True)
        source="wide_span_programmable_source"
        source_variants=json.loads(z.read(f"{prefix}blockstates/{source}.json"))["variants"]
        for face, (_, y) in horizontal.items():
            assert source_variants[f"facing={face},industrial_large=true"] == {
                "model":f"{ns}:block/large_equipment/{source}/0","y":y}
        check_model(json.loads(z.read(f"{prefix}models/block/large_equipment/{source}/inventory.json")),source)
        assert json.loads(z.read(f"data/{ns}/loot_tables/blocks/{source}.json"))["pools"]
        assert json.loads(z.read(climbable))==tag
        for id_ in uhv_ids:
            for folder in ("recipes", "loot_tables/blocks"):
                json.loads(z.read(f"data/{ns}/{folder}/{id_}.json"))
        for id_ in all_ids|uhv_ids:
            for path in (f"blockstates/{id_}.json",f"models/item/{id_}.json"):
                assert prefix+path in names,path
        # Validate exact baked dispatch, not just the number of entries:
        # a wrong orientation or section index can have the correct count.
        def check_packaged_model(path):
            model=json.loads(z.read(path))
            check_model(model,path)
            textures=model.get("textures",{})
            for texture in textures.values():
                if texture.startswith(ns+":"):
                    assert prefix+"textures/"+texture.split(":",1)[1]+".png" in names,(path,texture)
            for element in model["elements"]:
                for face in element.get("faces",{}).values():
                    texture=face.get("texture","")
                    if texture.startswith("#"):
                        assert texture[1:] in textures,(path,texture)
        for layout in layouts:
            id_=layout["id"]
            cells=layout["w"]*layout["h"]*layout["d"]
            model_base=f"{ns}:block/advanced/{id_}/"
            for i in range(cells):
                check_packaged_model(f"{prefix}models/block/advanced/{id_}/{i}.json")
            check_packaged_model(f"{prefix}models/item/{id_}.json")
            master={f"facing={face},large={large}":{"model":model_base+"0","y":y}
                    for face,(_,y) in horizontal.items() for large in ("true","false")}
            path=f"{prefix}blockstates/{id_}.json"
            assert json.loads(z.read(path))=={"variants":master},path
            sections={f"cell={i},facing={face}":{"model":model_base+str(i if i<cells else 0),"y":y}
                      for i in range(1,72) for face,(_,y) in horizontal.items()}
            path=f"{prefix}blockstates/{id_}_industrial_section.json"
            assert json.loads(z.read(path))=={"variants":sections},path
            fallback={f"cell={i},facing={face}":{"model":model_base+"0","y":y}
                      for i in range(1,4) for face,(_,y) in horizontal.items()}
            path=f"{prefix}blockstates/{id_}_cabinet.json"
            assert json.loads(z.read(path))=={"variants":fallback},path
            loot=json.loads(z.read(f"data/{ns}/loot_tables/blocks/{id_}.json"))
            assert loot["pools"][0]["entries"][0]["name"]==f"{ns}:{id_}",id_
        print(f"Verified all {len(layouts)} cabinet inventory models, textures, master and section rotations.")
        for cls in ("EmbeddedAcGenerator","EmbeddedAdvancedConverter","EmbeddedSynchronizer","EmbeddedHvdcConverter","HvdcScreen","GovernorScreen","physics/ValveHealth","physics/ReactiveBankSizing"):
            assert f"io/github/jvfl2006/{ns}/{cls}.class" in names,cls
    print("Packaged AC expansion model and native class contracts passed.")
