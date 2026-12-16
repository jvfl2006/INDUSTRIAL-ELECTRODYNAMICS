"""Strong preflight for one visually giant AC collector, not an assembled gallery."""
import json
from pathlib import Path
root=Path("src/main/resources/assets/industrialelectrodynamics")
name="generator_ac_pickup_star_industrial"
obsolete=("generator_industrial_outlet_", "generator_industrial_cabinet_base")
for f in Path("src/main/resources").rglob("*"):
    if f.is_file() and any(bad in str(f) for bad in obsolete):
        raise AssertionError(f"forbidden gallery asset {f}")
registry=Path("src/main/java/io/github/jvfl2006/industrialelectrodynamics/GeneratorRegistry.java").read_text()
catalog=Path("src/main/java/io/github/jvfl2006/industrialelectrodynamics/CreativeCatalog.java").read_text()
for bad in obsolete:
    assert bad not in registry and bad not in catalog, bad
assert registry.count('item("'+name+'"') == 1
for locale in ("pt_br","en_us"):
    data=json.loads((root/"lang"/(locale+".json")).read_text(encoding="utf8"))
    for key in data:
        assert not any(x in key for x in obsolete), (locale,key)
    assert data["block.industrialelectrodynamics."+name]
    assert data["item.industrialelectrodynamics."+name]
model=json.loads((root/"models/block"/(name+".json")).read_text(encoding="utf8"))
assert len(model["elements"])>=180,"giant collector must not regress to a decorative cube"
for e in model["elements"]:
    assert all(0<=lo<hi<=16 for lo,hi in zip(e["from"],e["to"])),e
    assert set(e["faces"])=={"north","south","east","west","up","down"}
    for f in e["faces"].values():assert f["texture"][1:] in model["textures"]
assert sum(1 for x in model["elements"] if x["from"][1]>=11)>=36,"missing four raised ceramic HV bushings"
for key in ("steel","panel","copper","ceramic","silver","vent"):
    assert key in model["textures"], key
for axis in "xyz":
    state=json.loads((root/"blockstates"/(name+".json")).read_text(encoding="utf8"))
    assert state["variants"]["axis="+axis]["model"].endswith("_empty")
blank=json.loads((root/"models/block"/(name+"_empty.json")).read_text())
assert not blank["elements"], "world body must render exactly once by BER"
renderer=Path("src/main/java/io/github/jvfl2006/industrialelectrodynamics/GeneratorMachineRenderer.java").read_text()
assert "p.scale(5,4,3)" in renderer
assert 'part(p,b,s,"generator_ac_pickup_star_industrial"' in renderer
electrical=Path("src/main/java/io/github/jvfl2006/industrialelectrodynamics/GeneratorElectricalBlock.java").read_text()
assert "IndustrialCollectorGeometry.terminals(s.getValue(AXIS))" in electrical
assert "static final class IndustrialTerminal" not in electrical
picker=Path("src/main/java/io/github/jvfl2006/industrialelectrodynamics/IndustrialCollectorPickingClient.java").read_text()
# 172.58.1 performs explicit authenticated C2S interactions rather than
# synthesizing vanilla block hits outside the master voxel.
assert "IndustrialCollectorNetwork.send(" in picker
assert "new BlockHitResult(bestPoint,Direction.UP,bestMaster,false)" not in picker
print("IED_SINGLE_BLOCK_COLLECTOR_17258_ASSET_TOPOLOGY_PASS",len(model["elements"]))
