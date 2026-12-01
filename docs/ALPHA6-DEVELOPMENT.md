# Alpha.6 development scope (not a release)

Base: alpha.5 b0a77af5d96d76c21245ce518ad5e03302b9d120. The modular transformer is accepted as-is; its very short residual 640 Hz indication is not a release blocker.

## Electrical acceptance
- Compact transformer: reuse the existing adaptive backward-Euler guard, without forced state reset. Verify 60 Hz steady-state and switch-off in game.
- Three-phase: retain the existing four-conductor source, pi line and ganged breaker. Star and delta must emerge from physical wiring; no hidden neutral connection. Measure actual line-to-line RMS from simultaneous solver samples, never multiply arbitrary phase RMS by sqrt(3). Later add neutral current, sequence and unbalance diagnostics.
- Rectification: passive diode model, monophase and six-pulse three-phase bridge; ripple, reverse blocking and losses. Validate solver convergence and energy balance before registering devices.
- Inverters: averaged conversion model, explicit DC and AC terminals, power feedback, bounded storage and losses. Do not simulate PWM beyond solver bandwidth or create energy when input is absent.
- Protection: time-current behavior, thermal memory, fusible elements and coupled pole trips. Preserve existing equipment.
- Earthing: explicit physical return network with finite impedance; do not conflate numerical reference, neutral and protective earth.

## Visual direction (design targets, not implemented assets)
- Power cabinets: target 2 blocks high by 2 wide by 1 deep for major rectifiers/inverters; reserve physical volume with actual structure/placement checks, not decorative model overhang. Separate accessible DC and AC terminal bays with stable terminal indices. Include busbars, insulators, heat sinks, cooling grilles, service panels and status indicators.
- Three-phase supply and switchgear: target modular cabinet/bay design, phase-identifiable terminals, shared mechanical operation for ganged poles. Preserve existing registered blocks and worlds.
- Earth electrodes: visible rod or ground grid connection, no magic energy sink.
- Functional animations: contact motion linked to actual switching state; cooling linked to load/heat; faults and alarms reflect server-side electrical state. Avoid per-frame server network packets. Use existing MechanicalRenderers/MotionTrack where applicable.
- Interfaces: basic operating settings, advanced engineering settings, live diagnostics, measured rather than invented readings. Maintain existing industrial visual language.
- Final validation: resource JSON/model references, actual collision/selection and terminal alignment in all orientations, save/reload and breaking/placement, server TPS and client rendering, and electrical regressions. No standalone compact-only release.

No new device is considered implemented merely because its design target is listed here.
