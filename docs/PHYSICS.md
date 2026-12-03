# Physics reference and validation contract

IED extends the existing Power Grid circuit solver through circuit adapters. The reference equations below are benchmarks for experiments, not a claim that every upstream device or numerical pathway exactly implements them.

## Electrical quantities

Use SI units. DC voltage and current are signed; nominal sinusoidal AC voltage is RMS unless otherwise labeled. For sampled signals use time-weighted quantities:

- Ohm: V = IR; Kirchhoff: sum of signed currents at a node = 0, sum of voltage differences around a loop = 0.
- V(t) = Vdc + sqrt(2) Vac,rms sin(2πft + φ) for the sinusoidal reference source.
- RMS(x) = sqrt(sum(x² Δt) / sum(Δt)).
- Active power P = sum(v i Δt) / sum(Δt); energy E = sum(v i Δt), in J; 1 Wh = 3600 J.
- Apparent power S = Vrms Irms; PF = P/S when S > 0. For a sinusoidal steady-state load, Q = VI sin(φ); do not apply this identity blindly to distorted signals.

Frequency is derived from sampled electrical time, not rendered FPS or TPS. A nominal Minecraft tick represents 0.05 s; solver substeps and measurement windows matter. Check sampling adequacy and allow windows to settle.

## Reactive and magnetic reference models

- Capacitor: i = C dv/dt; E = CV²/2; Xc = 1/(2πfC).
- Inductor: v = L di/dt; E = LI²/2; XL = 2πfL.
- Local IED reactive companions use trapezoidal integration; upstream devices may differ. Abrupt topology or parameter changes can cause numerical ringing.
- Ideal transformer reference: V2/V1 = N2/N1; inverse current ratio at ideal load. Real modeled winding resistance, magnetic paths and saturation introduce departures. Steady DC cannot sustain ideal transformer secondary voltage.
- Balanced sinusoidal three-phase reference: star Vline = sqrt(3) Vphase, Iline = Iphase; delta Vline = Vphase, Iline = sqrt(3) Iphase. P = sqrt(3) Vline Iline PF only under balanced conditions.

## Conductors and energy budgets

- R(T) = ρ20 L/A × [1 + α(T − 20°C)] for the linear temperature approximation; voltage drop IR and Joule loss I²R.
- IED cable profiles use geometry or paid-length estimates, with PG thermal/placement backend. Contact taps and distributed impedance are approximations.
- Converter/charger audit: E_in − E_out − E_loss − ΔE_stored = residual. Define the measurement boundary, sign and same time interval. A buffer can make instantaneous output exceed input temporarily without creating net energy. Do not infer efficiency from unmatched transient readings.
- Lead-acid: capacity in Ah, SOC, OCV, internal resistance, polarization, temperature and energy are lumped quantities. SOC change must follow signed terminal charge and modeled efficiency. The geometry compiler estimates material utilization and capacity; it is not a cell-resolved chemistry solver.
- Charger uses a finite 500 J buffer and a documented 92% conversion efficiency parameter; measured overall efficiency may differ. See [charger](lead-charger.md).
- Inverters use averaged switching, not transistor-level PWM. Rectifiers have finite diode drop and resistance.

## High voltage and limits

Arc, corona, ground and exposure models are game-scale approximations with bounded spatial queries and fictional damage effects. They are not clinical or electrical safety predictions. No claim of full distributed RLC, synchronized cross-island waveforms, field solver or universal conservation under topology edits.

Further technical notes: [reactive models](ALPHA-0.2.1.md), [converters](ALPHA6-CONVERTERS.md), [cables](ied-cables-alpha.md), [battery](lead-acid-design.md), [high voltage](ALPHA7-HIGH-VOLTAGE-ENGINE.md), [audit](electrical-audit-patch.md). [Previous revision](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/blob/d1fb5e5e6e072385dcb543492b18c867601e7830/docs/PHYSICS.md) preserves the initial contract.
