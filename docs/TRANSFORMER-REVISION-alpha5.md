# Alpha.5 transformer consolidation

Baseline: ae4a6d5470018393ceebd91eead5233f77a918d9 (alpha.4).
No substation, transmission, protection, or compact transformer circuit changes.

- TX-001: fixed-length two-slot terminal collection with null placement for hidden contacts. Physical end indices stay 0/1. Remove old phantom wires manually if the supervisor reports them; no automatic deletion of saved wires.
- TX-002: transformer modular leakage and core branches detect repeated comparable alternating voltage increments and use eight solved backward-Euler steps. Normal operation keeps trapezoidal integration. Stored current/flux is not forcibly reset. This is numerical damping, not an arc/parasitic capacitance model.
- TX-003: frequency unavailable below 10 mV AC RMS; DC offset is excluded. Existing voltage RMS is unchanged.
- Supervisor uses the compact panel visual language and four tabs, real core projection, measured per-winding signed power, PF and Hz, core status, capacity and selection. The compact panel and its solver stay unchanged.

## Regression protocol
24 V RMS / 60 Hz / 64 substeps; 16-cell loop with two three-section windings.
- Formation and terminal hit testing, all orientations, only exposed end pads; existing valid cables remain.
- No-load ratios 100:100 23.879 V; 100:200 47.758 V; 200:100 about 12 V; 100:400 95.5 V.
- 100:200 resistive load: compare V / source W against alpha.4:
  100 ohm 47.412 V / 23.142 W; 50 ohm 47.070 V / 45.458 W; 20 ohm 46.066 V / 110.502 W; 10 ohm 44.467 V / 212.807 W; 5 ohm 41.532 V / 396.414 W.
- 0.1 H / 0.05 ohm: 47.755 V, 1.242 A load, 4.472 A source.
- 100 uF / 0.05 ohm: 48.624 V, 1.846 A load, 1.674 A source.
- 55 uF: 48.237 V, source 0.013 A, PF 0.966.
- Disconnect one primary cable, then repeat with source off. Observe transient peak, time to decay, frequency and source trip. Compare stored energy and dissipation; do not regard a voltage spike alone as an energy balance.
- Reconnect and confirm 60 Hz. Test energized reload, compact regression, diagnostics and all four GUI tabs.
- Frequency on near-zero AC should display unavailable (or zero according to existing panel formatting).
- Do not approve until in-game measurements establish regressions and transient behavior.