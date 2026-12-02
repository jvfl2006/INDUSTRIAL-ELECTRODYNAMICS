# IED resistor family (build 102 target)
Baseline e367b1384a4b4d468cc76b3dd7cd35ee90d670bb. Five new items in Electrical Components; 123 total. No change to existing capacitor/reactor settings or solver.

| ID | Range (ohm) | Rated W | Voltage V RMS | Current A RMS | Size (blocks) | Material |
|---|---|---:|---:|---:|---|---|
| resistor_bench | 1–100000 | 100 | 250 | 10 | 1×1×1 | Nichrome |
| resistor_ceramic | 0.1–10000 | 1000 | 1000 | 100 | 1×1×1 | Nichrome |
| resistor_industrial | 0.1–10000 | 10000 | 3600 | 300 | 2×1×1 | Nichrome |
| resistor_braking | 0.01–1000 | 100000 | 15000 | 1000 | 2×2×2 | FeCrAl |
| resistor_bank_module | 0.1–100000 | 500000 | 36000 | 2400 | 3×2×2 | FeCrAl |

Passive monitored branch, positive temperature coefficient; exact constant-input lumped thermal solution, actual solved V*I integrated in joules. Peak overstress dose uses sqrt(2) times nominal RMS as peak rating; power overload is thermal rather than instant. Failed branch is 1 GΩ (solver open approximation), latches in NBT; failed block cannot drop a replacement resistor. Thermal state cools in loaded world even without solved samples. Smoke near failure and emissive heater geometry above 525 C. Bank modules connect externally in series or parallel, no automatic multiblock aggregation. Config via creative/operator GUI, same permissions as lab. New parameters are game calibration, not certified ratings. All five have separate 3D geometry and terminal positions. No recipes added yet; creative testing first. Tests cover steady state, timestep consistency, failure latch, cooling, invalid settings, overvoltage, catalog adjacency. Forge CI and in-game tests pending.
