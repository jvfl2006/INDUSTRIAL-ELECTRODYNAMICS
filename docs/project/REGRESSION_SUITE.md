# Permanent regression suite (Build 130)
Pinned original baseline: f4672ab62da3ae3c7b5cd8a9f94511d7bb1c0b5c (129.3). Never modify it to make comparison pass.
- Every consolidation push runs candidate clean build + all JUnit tests, existing source/JAR/asset gates, and a separate original baseline checkout and clean test.
- Report aggregates actual XML, flags missing previously passing tests, fails on missing reports or failed baseline/candidate. Shared test identities do not establish identical assertions; direct solver/geometry parity tests supply additional evidence.
- Direct comparisons: per-substep convergence, differential voltage, load current and active instantaneous power, saved energy/state, charger API scalar readings, frequency sweep, scaled resistive network (18/66/258 nodes), exact vertex emission for two LOD modes, colors and three directions. Existing catenary and terminal tests remain.
- Timing is informational, not a speed gate: runner/JIT variability and shared backend/library effects. No memory/FPS result inferred.
- Pending actual runtime: live API graph, real chunk reload, client/server launch, GPU pixel rendering, gameplay effects and no-PG startup. Do not conflate passing unit tests with these acceptance checks.
- Original baseline resources and registry unchanged gate remains. Static no-PG check is separate and not a live startup proof.
