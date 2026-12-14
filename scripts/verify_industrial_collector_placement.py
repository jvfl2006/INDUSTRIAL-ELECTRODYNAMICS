"""Structural preflight for industrial outlet item click-on-master placement."""
from pathlib import Path
root=Path("src/main/java/io/github/jvfl2006/industrialelectrodynamics")
item=(root/"IndustrialCollectorOutletItem.java").read_text(encoding="utf-8")
reg=(root/"GeneratorRegistry.java").read_text(encoding="utf-8")
for phrase in (
    "state.getBlock() instanceof GeneratorElectricalBlock.AcPickup",
    "IndustrialCollectorLayout.position(master, axis, port)",
    "level.isEmptyBlock(outlet)",
    "new BlockHitResult(",
    "Vec3.atCenterOf(outlet)",
    "return super.useOn(new UseOnContext(",
    "return super.useOn(context);",
):
    assert phrase in item, phrase
assert "setBlock(" not in "\n".join(l for l in item.splitlines() if not l.strip().startswith(("//","*","/*"))), "Never bypass vanilla placement"
for port,name in enumerate("abcn"):
    assert f'outletItem("generator_industrial_outlet_{name}",INDUSTRIAL_{name.upper()},{port})' in reg
    assert f'item("generator_industrial_outlet_{name}"' not in reg
print("IED_COLLECTOR_CLICK_PLACEMENT_SOURCE_GUARD_PASS")
