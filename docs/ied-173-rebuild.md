# 173 rebuild gates

Exact playable 172.69 baseline: 161cdfde0bf73be7bbabbe5b5826400406fbdf26 (run 50343561557).
Do not merge or cherry-pick the old 173 series. Preserve authority and graph schema, UUIDs, wiring and numerical history. Never silently reclassify old winding resistance or change loaded electrical parameters.

Stages, each with independent commits and green CI before the next stage:
1. Presentation-only corona heartbeat and fade; all existing electrical model files unchanged.
2. Reproduce 2 kV DC insulated terminal pair; derive gameplay corona threshold from equipment envelope and exposure, isolate electrical changes from visual changes. Compare old and new AC/DC islands and reload a baseline-generated checkpoint.
3. Generator excitation: preserve R/L of existing saved devices; introduce explicitly versioned geometry, bounded field saturation and coherent thermal accounting. Test at identical fixed voltages and full energized legacy fixtures, including 2 kV DC, three-phase armature, asynchronous snapshots, save/reopen. Do not change test supply voltage just to pass.
4. New isolated DC-DC converter compact and industrial; test solver integration, energy balance, CV/CC, reverse flow/limits, invalid inputs, persistence, loading/unloading, radio and GUI. Existing model behavior remains unchanged without new devices. New models/textures and recipes are registered only after electrical validation.
5. Run full tests, real Forge fresh/restart smoke, baseline comparison (MSPT and no new suspended islands), legacy checkpoint fixtures. Investigate every suspension and do not mark complete until all gates and packaged artifact verified. Real user-world validation is a separate final prerequisite for declaring compatibility.

The 173 and 173.1 JARs are not approved for production saves. The new branch is an internal candidate; use backup copies only until verified.
