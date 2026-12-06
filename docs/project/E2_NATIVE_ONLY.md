# Native-only cleanup candidate

Reference: ce007afabfc93c502bd5453709d7ff8c7b80223a, audit run 47606375513.
All 397 historical tests, 8 audit-tool tests, fresh no-PG Forge fixture and restart passed there.
The old branch remains unchanged for comparison. This branch removes the PG compile dependency and the following source files, derived from the direct bytecode inventory plus known legacy-only callers. This is a coordinated deletion candidate, **not** an accepted release. Native compilation and native test compilation must pass; legacy-specific historical tests will need explicit separation, not silent omission. Ordinary-world activation and graphical/production-JAR acceptance remain pending.
The old wire definitions move into test resources for original assertions; upstream attribution is preserved.

## Removed production files
- ArcChannelWire.java
- BatteryCaseBlock.java
- BatteryPortWire.java
- ChargerOutputWire.java
- ConventionalContacts.java
- ConverterBlock.java
- ConverterEntity.java
- ConverterModel.java
- DM300ProbeLink.java
- DM300Runtime.java
- DischargeConductors.java
- EmbeddedLiveMna.java
- EmbeddedWorldBridge.java
- EmbeddedWorldCommands.java
- EmbeddedWorldGraphView.java
- GridBlock.java
- GridEntity.java
- IedCablePlacement.java
- IedElectricBehaviour.java
- IedElectricBlock.java
- IedElectricBlockEntity.java
- IedHangingCableEntity.java
- IedHorizontalElectricBlock.java
- IndustrialCableItem.java
- IndustrialCableRuntime.java
- InverterPortWire.java
- LabDeviceBlock.java
- LabDeviceEntity.java
- LargeEquipmentSection.java
- LeadChargerBlock.java
- LeadChargerCircuit.java
- LeadChargerEntity.java
- LegacyAuthorityBridge.java
- LegacyCableClientRegistration.java
- LegacyCableInstallationCapture.java
- LegacyDischargeTargetResolver.java
- LegacyPanelDispatch.java
- LegacyRoutedGeometry.java
- LegacyTerminalAdapter.java
- LegacyTopologyObserver.java
- LinkedCoilBlock.java
- LinkedCoilEntity.java
- MetalNetworkBridge.java
- MonitoredResistance.java
- NativeArcLink.java
- NativeAuthoritySmokeFixture.java
- NativeCableTarget.java
- NativeLink.java
- NativeShockEvents.java
- PersistentGridDevice.java
- PersistentGridRuntime.java
- PersistentGridSeriesDevice.java
- PersistentResistorBranch.java
- PersistentSourceCoupling.java
- PersistentTeslaDevice.java
- PhaseBlock.java
- PhaseEntity.java
- PhaseModel.java
- PowerDiodeWire.java
- PowerGridCableAccess.java
- PowerGridCircuitAccess.java
- PowerGridConnectionAccess.java
- PowerGridGraphReader.java
- PowerGridReadAccess.java
- ProgrammableSourceBlock.java
- ProgrammableSourceEntity.java
- ProtectionBlock.java
- ProtectionEntity.java
- ProtectionModel.java
- RectifierCircuit.java
- ResistorBlock.java
- SaturableCoreWire.java
- SolverVoltageHistory.java
- SupervisorBlock.java
- SupervisorEntity.java
- SurgeClampWire.java
- TeslaBlock.java
- TeslaEntity.java
- TeslaInputWire.java
- TransformerBlock.java
- TransformerCircuitModel.java
- TransformerConductorBlock.java
- TransformerConductorEntity.java
- TransformerEntity.java
- TrapezoidalReactiveWire.java
- WorldDischargeEngine.java
- mixin/CableRenderDistanceMixin.java
- mixin/CableVisualPartMixin.java
- mixin/CableVisualWorldMixin.java
- mixin/ElectricDischargeMixin.java
- mixin/EmbeddedDefaultMnaMixin.java
- mixin/EmbeddedJavaBackendMixin.java
- mixin/HangingContactMixin.java
- mixin/HangingWireVisualMixin.java
- mixin/IndustrialCableMixin.java
- mixin/LegacyJunctionRetirementMixin.java
- mixin/PersistentCablePartMixin.java
- mixin/PersistentElectricBehaviourMixin.java
- mixin/PersistentWorldNetworksMixin.java
- mixin/SolverVoltageHistoryMixin.java
- visual/IedHangingCableRenderer.java

## Test migration
The pinned baseline ce007afabfc93c502bd5453709d7ff8c7b80223a retains every original regression and direct Power Grid comparison. The independent CI runs that complete historical suite in a separate job; it never adds Power Grid to the candidate classpath.
Four obsolete or comparison-only test files leave the candidate source set: EmbeddedEquipmentParityTest, EmbeddedLiveMnaTest, PersistentTwoTerminalCircuitTest, DM300ProbeCircuitAuditTest. Native construction assertions are retained as NativeEquipmentConstructionTest, and DM300 probe coverage already has EmbeddedDM300ProbeCircuitAuditTest. Native cable geometry and renderer tests remain, while exact upstream comparison is kept on the pinned baseline. Other circuit tests were ported without changing their electrical assertions; compilation and numerical test outcomes are pending.

## E2 vertical cable regression
Run 47607765479: production and test compilation succeeded; 371 of 372 native tests passed, historical reference suite passed. The new raw-catenary test exposed inherited signed lengths/UV offsets for descending vertical spans. Correct absolute span length, sampling count and cumulative segment length while retaining signed endpoint coordinates. Added regression for both directions and four sampling resolutions. Pending CI; historical pinned upstream comparison remains unchanged by design.

## E2 independent audit result and attribution correction
Run 47608020072 passed native compilation, native regression tests, historical 397-test suite, packaging, dedicated Forge runtime and restart without PG. Inventory: 650 IED classes, zero direct PG linkage and zero potential indirect linkage. Strict gate reported only missing embedded upstream LICENSE and NOTICE. Source attribution remains intact under solver-lab; move attribution copy into processResources so ordinary and JarJar archives consume the same legal files. The gate remains unchanged. New CI validation pending; ordinary-world activation and graphical/production-JAR acceptance remain outstanding.

## E3 test candidate
Run 47608467646 passed all E2 gates, including zero static blockers and zero transitive PG linkage. It uploaded diagnostics only, not a playable archive. E3 enables native registration and per-dimension authority in normal worlds (including integrated servers), isolates automated fixture guards to development-only dedicated servers, and exercises the same acceptance scenarios using a normal-world name without the old authority-smoke environment variable. New-world testing only; migration of existing PG worlds is unsupported. Publish the reobfuscated JarJar artifact only after the audit job succeeds. Graphical and packaged-client acceptance remain manual test-candidate gates, not a release claim.
