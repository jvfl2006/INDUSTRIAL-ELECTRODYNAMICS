# IED 172.60 — audit of turbine, steam/HBM, mechanical/electrical and client interfaces

## Audited baseline and scope
Baseline `744d647` is the released 172.59 steam-transfer hotfix. This review touches the operational surfaces involved in the reported three-turbine stall: 27 Leviathan runtime classes, Forge IFluidHandler/HBM beta.2 ABI, SteamCircuit/Simulation/WorkLedger/IF97, duct adapters and Mixin, 4-orientation assembly, relief valve and NBT, turbine/mechanical shaft interface, native generator/cables, radio-over-radio/ICS observations, and the existing 5x4x3 collector. Full mod regression includes many more numerical and native unit tests. This is **not** a claim of line-by-line validation of all 579 Java classes, Oculus rendering, or a full live HBM FluidNet network with placed pipes.

## Definite defect newly found and corrected in 172.60
**HIGH — Multi-stage energy ledger used first-stage exhaust as final exhaust.** In `LeviathanSteamCircuit.prepare(max,profile,target)`, the original loop assigned `out` only when `stageGrade==grade`, even though it accumulated shaft work for every stage. Result: downstream exhaust enthalpy was overstated, usable work clipped against only the first stage's temperature drop, rejected heat misstated. Fix uses the **last** stage outlet energy; input remains first stage, shaft work sums actual stage budgets and rejected energy is residual. Added exact per-target/IF97 regression cases.

## Audit of 172.59 steam hotfix
- CONFIRMED: Old `claimExhaustNozzle` was removed; no SIMULATE elects a single winner.
- CONFIRMED: Quotas are stable per tick, disjoint among nozzles, sum to exactly one shared tank's initial snapshot, and decrement only after actual `EXECUTE`; unit tests cover 1500 seeded ticks and all connection masks, plus the 1000 ULTRA / 10000 SUPER / 100000 DENSE / 1000000 NORMAL chain.
- CONFIRMED AGAINST SUPPLIED HBM BETA.2 BYTECODE: `ForgeFluidHandlerAdapter.getFluidAvailable` calls `drain(SIMULATE)`, `useUpFluid` calls `drain(SIMULATE)` then `drain(EXECUTE)`, and `FluidNet` credits receivers before provider debit. Reflection symbols for box pipes and inherited `tryProvide/trySubscribe` match this JAR. The IED bridge's `side` parameter is the machine-facing side, matching the adapter ctor; the HBM connector sees the opposite side as required.
- IMPROVED RUNTIME FIXTURE: The prior real-HBM fixture incorrectly assumed one of three nozzles should advertise an entire reservoir in isolation. Now it verifies all three, repeated SIMULATE and final consumption. Added mode 5 using three **actual formed world controllers** plus real HBM beta.2 Forge adapters with receiver-credit-before-source-debit and the precise user cascade. This is stronger than pure-Java tests but still bypasses placed HBM ducts/FluidNet update scheduling.

## Other subsystems reviewed
- Engine/shaft: driven torque and RPM pass through native mechanical transmission and WorkLedger; regression suite exercises back-drive, clutch, torque, rotor limits and inverter/generator interactions. Do not claim shader or full loaded Create power-net compatibility.
- Pressure/thermal: relief valves each have 80-tick schedules, persistence and grade-equivalent lost-mass ledgers. Existing tests cover valve discharge while tripped and load/reload.
- ROR/ICS: recorded Leviathan telemetry is observer-only; HBM ROR commands require admin-enabled control on each machine, and the optional mixin is skipped if HBM absent. This audit did not change those controls.
- Electrical/native cables: full unit regression includes converters, protection, transformers, generators and cable topology. It cannot validate all interactive cable clicks in Minecraft.

## Outstanding critical and high risks; not claimed fixed
1. **CRITICAL for users of the collector:** 172.59/172.60 inherit 172.58's very large AC collector. The block's large visual model is not reliably backed by per-voxel collision; the original native cable terminal ray only fabricates a hit outside the anchor position; GUI and A/B/C/N terminals were reported nonfunctional in game. The separate 172.58.1 experiment did not pass field validation and is deliberately not merged into this steam-focused audit.
2. **HIGH HBM shared-tank protocol residual:** HBM FluidNet credits receiver before debiting origin and provides no transactional acknowledgement of actual source quantity. Per-tick disjoint quotas mitigate the multiple-nozzle overcount but cannot guarantee atomicity if an external drain or a relief event depletes the source between advertisement and debit. Do not advertise "impossible to duplicate under all mods/load orders".
3. **MEDIUM output-port mask:** `connectedExhaustMask()` counts any adjacent BlockEntity, not the actual HBM steam-grade network or its pressure, which can split quotas among irrelevant neighbours. This reduces throughput and can delay a small final remainder; fixing this requires a real HBM network fixture and typed pipe introspection.
4. **MEDIUM silent optional bridge failure:** `IedHbmBoxDuctBridge` swallows reflection exceptions. If an HBM version differs, the duct may look disconnected without a clear operator-level warning.
5. **UNVERIFIED graphics/client:** Oculus/Embeddium shader frame pacing, collector terminal interaction, graphics culling and box-duct visual joining must be checked in a real client before product sign-off.

## Acceptance policy
The 172.60 candidate must pass all numerical tests, native build audit and, when the production job is available, actual Forge server fixtures with HBM beta.2 and absent HBM. A green CI is not equivalent to the user's three-turbine placed-pipe gameplay. Maintain unique version names and don't modify historical branches or world saves.
