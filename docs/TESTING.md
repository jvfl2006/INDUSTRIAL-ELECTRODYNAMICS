# Closed-alpha test protocol

Baseline: build 114, commit `d1fb5e5e6e072385dcb543492b18c867601e7830`. All results below are theoretical references or requested checks, not completed test reports. CI success is not in-game acceptance.

Use a fresh creative world, exact dependencies, a stable measurement window and short conductors. Record source settings, actual measured terminal voltage, current, component parameters, units, sampling configuration, screenshots and game logs. Compare against measured terminal voltage if nonzero source/cable resistance changes the nominal result. Suggested initial steady-state tolerance: 2% for simple DC/AC resistor benchmarks after accounting for display rounding and modeled losses; investigate rather than force-fit deviations. Other tests require model-specific tolerance.

| ID | Setup | Expected reference |
| --- | --- | --- |
| DC-01 | 24 V DC across 10 Ω, source not limiting | 2.4 A, 57.6 W at actual 24 V |
| DC-02 | 24 V across 10 Ω + 20 Ω in series | 0.8 A, 8 V and 16 V |
| DC-03 | 24 V across parallel 10 Ω and 20 Ω | 2.4 A + 1.2 A = 3.6 A |
| AC-01 | 24 V RMS sine, 60 Hz, 10 Ω | 2.4 A RMS, 57.6 W, peak V ≈ 33.94 V |
| AC-02 | 10 mH ideal reactor, 60 Hz | XL ≈ 3.77 Ω; compare with measured winding loss |
| AC-03 | 470 µF ideal capacitor, 60 Hz | XC ≈ 5.64 Ω; current leads voltage in sinusoidal steady state |
| TX-01 | 120 V RMS primary, turns ratio 2:1, light load | ideal 60 V RMS secondary; record actual losses |
| 3PH-01 | Balanced 100 V phase RMS star, 10 Ω per phase | 173.2 V line-line, 10 A per phase, 3 kW total ideal |
| 3PH-02 | Unequal star loads with neutral, then floating neutral | compare phase/neutral current and voltage displacement with hand-calculated circuit |
| CAB-01 | Known profile and length, measured DC current | drop = IR, heat power = I²R using modeled resistance/temperature |
| BAT-01 | Assembled default 6S1P pack; compare 10 Ω and 50 Ω loads | approximately Vterminal/R, positive discharge current, SOC decreases |
| CHG-01 | Adequate 24 V DC input, 14.4 V absorption, 13.6 V float, 20 A limit | charge current within limit; SOC increases; audit input, output, loss and buffer energy |
| CONV-01 | Rectifier with and without filter; inverter supplied by DC | expected waveform trends; audit energy over matched interval; no sustained output from depleted buffer |
| PROT-01 | Game-only controlled overload and fault | inspect trip status, thresholds, reset behavior, persistence |
| HV-01 | Game-only contact/arc scenarios with floating and referenced circuits | compare against stated game model; no real-world safety inference |
| SAVE-01 | Save/reopen and unload/reload representative assemblies | no crashes, duplicated inventory/energy or unexpected topology change |
| PERF-01 | Repeat with larger networks | record TPS, solver sampling, lag and topology changes |

## Reporting

Report PASS / FAIL / BLOCKED / NOT RUN for each test, plus exact observed and expected values, derivation and reproduction steps. Separate physics discrepancies from rendering, UI and crashes. Use the issue templates. Do not perform real-world energized or high-voltage experiments based on this guide.

Run automated regression tests through CI or `gradle --no-daemon test` in the prepared development environment. The earlier foundation and source tests are recorded in [Previous revision](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/blob/d1fb5e5e6e072385dcb543492b18c867601e7830/docs/TESTING.md); additional component-specific protocols remain in their linked development notes.
