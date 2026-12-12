"""Static urban asset gate. In-game screenshots remain a separate requirement."""
import json,pathlib,struct,zlib
root=pathlib.Path(__file__).resolve().parents[1]
ns="industrialelectrodynamics"
a=root/"src/main/resources/assets"/ns
d=root/"src/main/resources/data"/ns
ids=["urban_street_led","urban_street_sodium","urban_floodlight","urban_high_bay","urban_ceiling_led","urban_tube_light","urban_concrete_pole","urban_wood_pole","urban_crossarm","urban_street_bracket","urban_transformer_bracket","urban_pole_transformer_single","urban_pole_transformer_three","urban_distribution_board","urban_energy_bridge"]
checked=set()
recipes=set()
for id_ in ids:
    b=json.loads((a/"blockstates"/(id_+".json")).read_text())
    assert b.get("variants"),id_
    for variant in b["variants"].values():
        model=variant["model"].split(":",1)[1]
        if model in checked:continue
        checked.add(model)
        m=json.loads((a/"models"/(model+".json")).read_text())
        for e in m["elements"]:
            lo,hi=(-16,32) if id_.startswith("urban_pole_transformer_") else (0,16)
            assert all(lo<=x<y<=hi for x,y in zip(e["from"],e["to"])),(id_,e)
            for face in e["faces"].values():
                assert face["texture"][1:] in m["textures"],(id_,face)
                if "uv" in face:assert len(face["uv"])==4 and all(0<=v<=16 for v in face["uv"]),(id_,face)
        for value in m["textures"].values():
            if value.startswith(ns+":"):
                p=a/"textures"/(value.split(":",1)[1]+".png")
                data=p.read_bytes()
                assert data[:8]==b"\x89PNG\r\n\x1a\n" and struct.unpack(">II",data[16:24])==(32,32),p
                i=8; compressed=b""
                while i<len(data):
                    size=struct.unpack(">I",data[i:i+4])[0]; kind=data[i+4:i+8]; payload=data[i+8:i+8+size]
                    assert zlib.crc32(kind+payload)==struct.unpack(">I",data[i+8+size:i+12+size])[0],p
                    if kind==b"IDAT":compressed+=payload
                    i+=12+size
                assert len(zlib.decompress(compressed))==32*(1+32*4),p
    assert (a/"models/item"/(id_+".json")).is_file()
    r=json.loads((d/"recipes"/(id_+".json")).read_text())
    signature=tuple(tuple(r["key"][c]["item"] if c!=" " else "" for c in row) for row in r["pattern"])
    assert signature not in recipes,(id_,"duplicate urban recipe")
    recipes.add(signature)
    assert (d/"loot_tables/blocks"/(id_+".json")).is_file()
print(f"Urban static asset gate: {len(ids)} equipment IDs, {len(checked)} models")
