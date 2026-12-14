"""Read-only source preflight for IED 172.60 cross-subsystem audit."""
from pathlib import Path
d=Path("src/main/java/io/github/jvfl2006/industrialelectrodynamics")
s=(d/"turbine/leviathan/LeviathanSteamCircuit.java").read_text()
assert "if(stageGrade==grade)input=budget.inputJ();" in s
assert "out=budget.exhaustJ();" in s
assert "if(stageGrade==grade)input=budget.inputJ();out=budget.exhaustJ();" not in s
budget=(d/"turbine/leviathan/LeviathanExhaustBudget.java").read_text()
port=(d/"turbine/leviathan/LeviathanGuardedPort.java").read_text()
assert "remaining[outletIndex]-=amount" in budget
assert "action.execute()" in port
assert "claimExhaustNozzle" not in (d/"turbine/leviathan/LeviathanWorldOperation.java").read_text()
fixture=(d/"turbine/leviathan/LeviathanServerFixture.java").read_text()
assert 'IED_LEVIATHAN_THREE_STAGE_HBM_PASS' in fixture
assert 'validateThreeHbm(' in fixture
assert 'exhaustPorts=new Object[3]' in fixture
assert "getFluidAvailable" in fixture and "transferFluid" in fixture and "useUpFluid" in fixture
assert "if(mode.equals(\"5\"))" in fixture
assert 'HbmBoxDuctConnectionMixin' in (d/"mixin/IedRorMixinPlugin.java").read_text()
assert "IedHbmBoxDuctBridge.connects" in (d/"mixin/HbmBoxDuctConnectionMixin.java").read_text()
assert "recordLeviathan" in (d/"ics/IcsServerTelemetry.java").read_text()
# This known bug must NOT be marked as solved by the steam audit.
collector=(d/"GeneratorElectricalBlock.java").read_text()
assert "IndustrialCollectorGeometry.shape(s.getValue(AXIS))" in collector
assert 'getCollisionShape(BlockState s,' not in collector[collector.find("static final class AcPickup"):collector.find("static final class Commutator")]
print("IED_17260_SUBSYSTEMS_SOURCE_AUDIT_PASS")
