# IED Core Stability Overhaul — checkpoint

Baseline: Build 140, 42742a7c857147586a6eb0b724f7874be106583a; baseline CI 48616082187 green.

## Candidate history
- 141 (772bf3a): native exact matrix updates, grounded stamps, dirty matrix rebuild, stale branch rejection, four-terminal coupling sign, accepted warm-up histories and lifecycle cleanup.
- 142 (8667a16): implicit piecewise magnetic companion, guarded Newton trials.
- 143 (5190219): persisted divergence diagnostics, suspension split isolation, accepted shaft reaction across rebuilds, battery rollback propagation.
- 144 (29f92d2): integrated cable current squared, stable thermal step, geometric cable split thermal properties.
- 145 (ad993e7): stable AC/DC moments, larger phasor window, finite dissipation checks. CI 48628700647 failed five Forge regressions; standalone solver succeeded.
- 146 (7a248f7): preserve exploratory nonlinear steps for non-opt-in hooks without weakening acceptance; idle armature accounting and resistance-only reactive continuity.
- 147 (83294b7): limited transactional retry of eligible AC generator + transformer islands from pre-tick checkpoints, double substeps up to 512. CI 48629890353 passed standalone, Forge regression and packaging steps; full game/restart result not yet confirmed at checkpoint.
- 148: additional BMS, charger, synchronizer and magnetic graph continuity changes; retry regression. Candidate pending CI.

## Scope / gates
100 registered items: 36 candidate implementations, 12 partial investigations, 52 pending. None is marked VALIDATED without individual acceptance evidence. All lots remain open. No final release promoted. The user's specific placed world, insulation trip timing, physical residual validation, complete adaptive retry coverage, full protection recovery and winding visual/structural checks remain open. Do not infer these from a green synthetic suite.

Reported repro: monophase generator → conventional terminals → modular transformer; insulation and collector trip, 328.669/173.714 kV peaks, zero-RPM trip sample, residual ~5498.92 at substep 5/128 after 200 iterations. Exact world unavailable; local checkout/network and graphical client unavailable in this session. Preserve genuine equipment limits and faults. Continue with evidence rather than claim 100 fixes.

## Dedicated gameplay insulation rebalance — Build 150
User-requested virtual differential winding peak thresholds (not continuous RMS ratings or real transformer design values): Standard 150 kV, Industrial HV 1.5 MV, Heavy Industrial EHV 5 MV, Monumental UHV 15 MV, Experimental 30 MV. Connector, cable, source, generator and numerical protections unchanged. Existing latched trips require the normal disconnected reset. This is not a solution to artificial numerical peaks or the pending insulation time/damage model. Build 149 CI 48637575572 completed successfully before this change. Build 150 CI pending.
