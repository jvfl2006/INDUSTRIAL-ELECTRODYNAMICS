# Alpha 7 — TESLA

Development branch: alpha7-tesla. Based on Alpha 6 commit b4840c40dfc311fe771b31a86322ef6f89d01511. Alpha 6 remains intact; the inherited inverter protection changes require CI and in-game validation.

## Scope
- Shared game-scale discharge and insulation physics; dynamic arcs, corona, extinction, re-ignition and electrical energy accounting.
- Circuit-integrated player contact and ground potential; fictional gameplay exposure effects rather than medical injury prediction.
- Insulating and arc-rated equipment, conductive Faraday suit with continuity and wear.
- Tesla coil multiblock with high-frequency averaged resonant model, energy budget, protection, diagnostics and procedural effects.
- Regression tests, bounded spatial queries and in-game validation.

## Build naming
CI produces industrial-electrodynamics-0.4.0-alpha.7-tesla-dev.<run>.<attempt>.jar with matching internal version. Mod ID remains unchanged. No automatic merge into stable branches.
