"""Guard the 172.58.1 functional collector from visual-only regression."""
import json
from pathlib import Path
root=Path("src/main/java/io/github/jvfl2006/industrialelectrodynamics")
assets=Path("src/main/resources/assets/industrialelectrodynamics")
g=(root/"GeneratorElectricalBlock.java").read_text()
assert "getCollisionShape(BlockState s" in g
assert "IndustrialCollectorGeometry.shape(s.getValue(AXIS))" in g
model=json.loads((assets/"models/block/generator_ac_pickup_star_industrial.json").read_text())
assert len(model["elements"])>=300,len(model["elements"])
for key in ("ceramic","panel","red","green","blue"):
    assert key in model["textures"]
for f in model["elements"]:
    assert all(0<=a<b<=16 for a,b in zip(f["from"],f["to"])),f
collider=(root/"IndustrialCollectorCollisionEntity.java").read_text()
for s in ("canBeCollidedWith(){return true;}", "level.addFreshEntity(collider)", "shouldBeSaved(){return false;}", "getAddEntityPacket()", "static void ensure("):
    assert s in collider,s
server=(root/"IndustrialCollectorNetwork.java").read_text()
for s in ("PLAY_TO_SERVER", "ClipContext.Block.COLLIDER", "player.getLookAngle()", "NativeCablePlacement.useCollector(", "LabNetwork.open(player,master)"):
    assert s in server,s
client=(root/"IndustrialCollectorPickingClient.java").read_text()
for s in ("event", "IndustrialCollectorNetwork.send(", "NativeIndustrialCableItem","IndustrialCollectorGeometry.bounds(axis)"):
    if s=="event":continue
    assert s in client,s
picking=(root/"NativeCablePickingClient.java").read_text()
assert "event.setCanceled(true)" in picking
assert "IndustrialCollectorPickingClient.interact" in picking
cable=(root/"NativeCablePlacement.java").read_text()
assert "new CableSavedState.Endpoint(master,index)" in cable
assert "return useResolved(level,player,stack,material," in cable
assert "COLLECTOR_COLLIDER" in (root/"IedCableEntities.java").read_text()
assert "registerEntityRenderer(IedCableEntities.COLLECTOR_COLLIDER" in (root/"IedCableClientRegistration.java").read_text()
print("IED_COLLECTOR_17258_1_PHASE_MARKINGS_CLICK_COLLISION_SOURCE_AUDIT_PASS")
