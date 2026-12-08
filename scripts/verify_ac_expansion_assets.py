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
catalog=(java/"CreativeCatalog.java").read_text()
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
uhv_ids={"uhv_core_pack","experimental_voltage_recorder","uhv_supervisor","uhv_tank_cladding","uhv_gantry_column","uhv_cooling_facade","uhv_service_deck","uhv_thermal_service","conversion_operations_console","substation_operations_console","lab_extended_terminal","lab_extended_junction","station_alarm_beacon","industrial_quality_recorder"}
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
assert len(json.loads((a/"blockstates/uhv_core_pack.json").read_text())["variants"])==6
print("41 AC item definitions, 24 cabinet layouts and 14 experimental expansion asset contracts checked.")
if len(sys.argv)>1:
    with zipfile.ZipFile(sys.argv[1]) as z:
        names=set(z.namelist())
        prefix=f"assets/{ns}/"
        for id_ in all_ids|uhv_ids:
            for path in (f"blockstates/{id_}.json",f"models/item/{id_}.json"):
                assert prefix+path in names,path
        for layout in layouts:
            id_=layout["id"]
            for i in range(layout["w"]*layout["h"]*layout["d"]):
                path=f"{prefix}models/block/advanced/{id_}/{i}.json"
                assert path in names,path
                check_model(json.loads(z.read(path)),path)
            path=f"{prefix}blockstates/{id_}_industrial_section.json"
            assert len(json.loads(z.read(path))["variants"])==71*4,path
        for cls in ("EmbeddedAcGenerator","EmbeddedAdvancedConverter","EmbeddedSynchronizer","EmbeddedHvdcConverter","HvdcScreen","GovernorScreen","physics/ValveHealth","physics/ReactiveBankSizing"):
            assert f"io/github/jvfl2006/{ns}/{cls}.class" in names,cls
    print("Packaged AC expansion model and native class contracts passed.")
