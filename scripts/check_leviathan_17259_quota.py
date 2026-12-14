"""Reject the original fake-lease and unsound three-adapter HBM provider layout."""
from pathlib import Path
root=Path("src/main/java/io/github/jvfl2006/industrialelectrodynamics/turbine/leviathan")
op=(root/"LeviathanWorldOperation.java").read_text(encoding="utf8")
part=(root/"LeviathanPartEntity.java").read_text(encoding="utf8")
fluid=(root/"LeviathanGuardedPort.java").read_text(encoding="utf8")
budget=(root/"LeviathanExhaustBudget.java").read_text(encoding="utf8")
bridge=(root/"IedHbmBoxDuctBridge.java").read_text(encoding="utf8")
assert "claimExhaustNozzle" not in op
assert "exhaustLeasePosition" not in op
assert "exhaustDrainAuthorized" not in part
assert "SHARED_EXHAUST_LEASE" not in fluid
assert "drainAllowed()" not in fluid
assert "exhaustQuota.getAsInt()" in fluid
assert "exhaustConsumed.accept(out.getAmount())" in fluid
assert "action.execute()" in fluid
assert "if(tick!=gameTick)" in budget
assert "Arrays.fill(remaining,0)" in budget
assert "remaining[outletIndex]-=amount" in budget
assert "connectedExhaustMask()" in part
assert "IedHbmBoxDuctBridge.tick(server,this)" in part
assert "hbm.provide().invoke" in bridge
assert "hbm.subscribe().invoke" in bridge
assert "getFluidInTank(int tank)" in fluid
print("IED_17259_HBM_QUOTA_NO_SIMULATE_LEASE_SOURCE_GUARD_PASS")
