"""Verify all voltage-class assets from the actual packaged jar."""
import hashlib, json, pathlib, sys, zipfile
with zipfile.ZipFile(sys.argv[1]) as jar:
    names = set(jar.namelist())
    prefix = "assets/industrialelectrodynamics/"
    lang = json.loads(jar.read(prefix+"lang/en_us.json"))
    data = json.loads(pathlib.Path("gradle/large_equipment_geometry.json").read_text())
    matrix = ["hv_bushing","ehv_bushing","hv_post_insulator","ehv_post_insulator","hv_suspension","hv_anchor","ehv_anchor","hv_breaker","ehv_breaker","hv_disconnector","ehv_disconnector","hv_earth_switch","hv_arrester","hv_current_transformer","hv_voltage_transformer","mv_breaker","hv245_breaker","mv_disconnector","hv245_disconnector","mv_earth_switch","hv245_earth_switch","ehv_earth_switch","mv_current_transformer","hv245_current_transformer","ehv_current_transformer","mv_voltage_transformer","hv245_voltage_transformer","ehv_voltage_transformer","mv_arrester","hv245_arrester","ehv_arrester","mv_bushing","hv145_bushing","mv_post_insulator","hv245_post_insulator","mv_suspension","hv145_suspension","ehv_suspension","mv_anchor","hv145_anchor"]
    layouts = {k["id"]: k for k in data}
    fingerprints = set()
    for id in matrix:
        k = layouts[id]
        n = k["w"]*k["h"]*k["d"]
        assert k["visual"]["voltage"] in (36,145,245,550), id
        inventory = json.loads(jar.read(prefix+"models/block/large_equipment/"+id+"/inventory.json"))
        item = json.loads(jar.read(prefix+"models/item/"+id+".json"))
        assert item["parent"] == "industrialelectrodynamics:block/large_equipment/"+id+"/inventory", id
        assert inventory["elements"], id
        expected = "industrialelectrodynamics:block/substation/"+id+"/"
        for material, texture in inventory["textures"].items():
            assert texture.startswith(expected), (id,texture)
            domain,resource = texture.split(":",1)
            blob = jar.read("assets/"+domain+"/textures/"+resource+".png")
            assert blob.startswith(bytes.fromhex("89504e470d0a1a0a")), (id,texture)
        fingerprint = hashlib.sha256(jar.read(prefix+"textures/block/substation/"+id+"/steel.png")).hexdigest()
        assert fingerprint not in fingerprints, id
        fingerprints.add(fingerprint)
        assert 1 <= n <= 324, id
        assert "block.industrialelectrodynamics."+id in lang, id
        for path in ("blockstates/"+id+".json","models/item/"+id+".json"):
            assert prefix+path in names, path
        assert "data/industrialelectrodynamics/loot_tables/blocks/"+id+".json" in names, id
        if n > 1:
            state = json.loads(jar.read(prefix+"blockstates/"+id+"_large_section.json"))
            assert len(state["multipart"]) == (n-1)*4, id
        for i in range(n):
            model = json.loads(jar.read(prefix+"models/block/large_equipment/"+id+"/"+str(i)+".json"))
            for el in model["elements"]:
                assert all(0<=x<y<=16.00001 for x,y in zip(el["from"],el["to"])), (id,i)
            assert model["textures"] == inventory["textures"], (id,i)
            for texture in model["textures"].values():
                domain,resource = texture.split(":",1)
                assert "assets/"+domain+"/textures/"+resource+".png" in names, (id,texture)
    print("Verified 40 exclusive voltage-class finishes, matching world/inventory materials and packaged texture assets.")
