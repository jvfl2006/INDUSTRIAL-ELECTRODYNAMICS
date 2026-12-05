# IED Electrical API 0.1 — additive foundation

Baseline: build-129.3-cable-render at f4672ab62da3ae3c7b5cd8a9f94511d7bb1c0b5c.
This is the full Industrial Electrodynamics JAR, not a standalone rewrite. Power Grid remains mandatory and its existing numerical code, wire topology, equipment registries, assets, network packets and NBT formats remain the baseline.

## Scope

- `api.ElectricalReadAccess` is a pure Java, read-only, provisional contract with typed source observations. No Minecraft, Power Grid, or solver imports in the API.
- `PowerGridReadAccess` adapts the current server-side source model, including the existing detached owner. It does not call getWorldNetworks, create models, request chunk tickets, invoke solver steps or mutate state.
- `SourceObservationMapper` copies the same nominal settings, completed measurement windows, accumulated energy and time step already used by the source. No alternate calculations. Snapshot is captured under the model monitor.
- Source observations distinguish LOADED, DETACHED_CONNECTED, DETACHED_PENDING, CATALOG_ONLY and UNAVAILABLE. A missing measurement is not a voltage of zero. DETACHED_CONNECTED means the existing runtime marked the device bound; it does NOT prove all downstream cables are connected. Location is a lookup, not a persistent identity.
- `/ied api status` and `/ied api source <x> <y> <z>` (permission level 2, current dimension) exercise this API without requiring loaded coordinates.
- This is an internal API; no third-party compatibility guarantee yet. It does not migrate any equipment, replace the solver, fix the topology or change the rendering.

## Acceptance

CI compiles the API with plain javac, verifies only allowed additive source changes relative to baseline, runs existing unit tests plus exact-copy/read-only tests and checks full packaged assets/classes. In-game checks still required:
1. Install the complete JAR in a copy of the 129.3 world; verify creative tabs and blocks.
2. With a working source, compare /ied source <pos> status and /ied api source <pos>. Measurements use the same existing completed window and can change over time.
3. At the distant load, run /ied api source <source pos> with no force load. Observe residency and whether solved samples increase. Compare resistor voltage/current independently.
4. Teleport, leave/reopen and recheck both diagnostics and cable rendering. The probe cannot repair a disconnected line.
5. Do not merge until existing electrical acceptance tests pass. No persistent schema or registration changes.

## Next steps

First expand read-only contracts for terminals, branch measurements and topology. Inventory actual circuit-building, residual, timestep and convergence requirements before defining write interfaces. Keep the current PG backend and existing equations in service until each new adapter passes baseline comparisons. Separating mathematical models from topology is a distinct step; no commitment to replacing the validated solver.
