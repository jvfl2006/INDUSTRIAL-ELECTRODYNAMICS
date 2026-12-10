# IED Core Stability Overhaul — checkpoint

Baseline: 42742a7c857147586a6eb0b724f7874be106583a, Build 140, baseline CI 48616082187 green.

## Current implementation
Build 141, 772bf3a76ad1e8730523b162305c7b15ee6b1920: native conductance updates and grounded stamps, preSolve dirty rebuild, stale branch/coupling validation, four-terminal transformer resistance sign, native warm-up history agreement, sparse nonzero preservation, network clear counters, targeted regressions and opt-in logging. CI 48626999963 was running at checkpoint; no new JAR promoted.

## Remaining gates
All ten lots remain open. 100 entries in [audit](core-stability-audit-100.md); 7 candidate implementations, 4 partial investigations, none validated at checkpoint. Required: confirm CI, investigate failed regression if any, then transactional solver retry and independent physical residuals, magnetic integration, mechanical samples/reaction and fault recovery; converters/batteries, cable thermal, persistent histories, winding visual and placed-world integration. No claim that the observed suspension is fixed. No tolerances or equipment ratings relaxed.

Reported repro: monophase generator → conventional terminals → modular transformer, insulation and collector trip, 328.669/173.714 kV peaks, zero-RPM trip sample, invalid residual ~5498.92 at substep 5/128 and 200 iterations. Exact full placed world not available in current environment. Local Git network unavailable; use GitHub connector and CI.
