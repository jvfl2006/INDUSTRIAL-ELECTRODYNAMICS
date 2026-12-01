# Alpha 0.2.1 — Reactive physics correction
## Diagnosis
Actual Power Grid 0.6.2 JAR has TRAPEZOID_APPROX=false; LRSeriesWire and CRSeriesWire use backward Euler and multiply stored state by 0.99999 per step. Lab observations at 24 V RMS, 60 Hz:
| Device | 64 microsteps I/P/PF | 128 microsteps I/P/PF | physical P |
| --- | --- | --- | --- |
| L=0.1 H, R=0.05 ohm | 0.639 A / 2.270 W / 0.148 | 0.637 A / 1.146 W / 0.075 | 0.0203 W |
| C=100 uF, ESR=0.05 ohm | 0.901 A / 3.214 W / 0.149 | 0.904 A / 1.638 W / 0.076 | 0.0409 W |

## Implementation
Series R-L: k=2L/h, i=(v+k*i_prev+vL_prev)/(R+k).
Series R-C: k=h/(2C), i=(v-k*i_prev-vC_prev)/(R+k).
Stamp G=1/(R+k) and Norton history source in Power Grid's MNA API; commit reactive v=v_terminal-R*i and i only after a finite converged solve. No per-step leakage; R is explicit. Source flag keeps stored-energy circuits active and prevents leaf pruning. No global changes to Power Grid.
Discrete conservation: E_new-E_old=h*(v_mid*i_mid-R*i_mid^2), with v_mid and i_mid endpoint averages. This is the exact trapezoidal discrete energy identity, not a guarantee of continuous-time accuracy at arbitrary step sizes or topology changes.
Frequency warping: omega_d=2*tan(pi*f*h)/h. At 64 substeps and 60 Hz expected IED currents near 0.632 A (L), 0.911 A (C). Measured terminal voltage and wire resistance determine exact results. Expected real powers ~0.020 W, ~0.0415 W, PF ~0.0013/~0.0019.
NBT migration preserves prior stored current or capacitor voltage, clears missing conjugate history. Both state variables saved together going forward. Configuration edits are bench operations: deenergize and discharge first; changing L/C is not modeled as an energy-conserving mechanical process.
Limitations: trapezoidal ringing under abrupt switching or stiff circuits, finite frequency warping, external Power Grid components still use their own models, topology/disconnection transients and floating networks require game validation. No arc or parasitic model. Do not infer whole-network conservation from pure companion tests.

## Retest
Back up world; replace 0.2.0 JAR with 0.2.1; set multiTicks=64. Do not replace existing blocks unless investigating a problem. Use only source + component, Rsource=0.01 ohm, 24 V RMS, 60 Hz, trip=100 A. L=0.1 H / R=0.05 ohm; C=0.0001 F / ESR=0.05 ohm.
Allow at least 20 game seconds before collecting readings (L/R time constant ~1.67 s); wait for fresh one-second windows. Initial criteria: |I-I_continuous| <= 1%; |P-I^2*R| <= max(0.005 W, 10% I^2*R); PF near P/S. Compare at 128 substeps afterwards. Repeat source/meter checks, charge/discharge, persistence and free LC tests before approving RLC or correction of PF.
