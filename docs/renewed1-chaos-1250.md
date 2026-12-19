# Renewed.1 1250-case deterministic fault bench

Exact production commit: edb0414f147593ef307d9279842d81581a4fe18f, descended from exact 172.69 (161cdfde0bf73be7bbabbe5b5826400406fbdf26). Test-only branch. No production modifications or released JAR. CI asserts the production diff is empty.

This is a model / runtime-boundary bench, not 1250 full Minecraft sessions. Each deterministic scenario has a name, one of five independently initialized electrical profiles (240 V DC, 24 V DC, 690 V DC, 120 V AC, shared earth), and a meaningful lifecycle or solver execution variation. Each starts with a live control circuit; assertions check relevant topology, durable state, independent control progression, local recovery or rejection semantics. Full-envelope corruption is tested for faithful rejection and raw preservation, not incorrectly treated as a recoverable ordinary component failure.

| Group | count | fidelity |
|---|---:|---|
| numeric | 150 | real network hooks/nonfinite input, three worker settings |
| topology | 150 | actual graph operations, live/reload/longer interval |
| machine | 120 | native model and control APIs; not placed block entities |
| concurrency | 120 | real owner edit and worker completion paths |
| persistence | 120 | edited NBT and actual authority load |
| residency-proxy | 100 | actual view-owner/event boundary, not Minecraft chunk tickets |
| integration-proxy | 100 | actual FE ledger and mechanical/environment calls, not external mod gameplay |
| environment-proxy | 100 | transient lightning/probe/contact boundary, not mob transformation in real world |
| recovery | 100 | actual checkpoint/owner recovery and repeated faults |
| dimension-proxy | 80 | independently owned native graphs, not multiple live ServerLevels or players |
| performance | 60 | 8–64 additional islands, graph/checkpoint churn, timed observations; no baseline speed gate yet |
| migration-synthetic | 50 | synthetic historical/corrupt metadata, not a corpus of historic actual worlds |
| Total | 1250 | first deterministic model-layer bench |

Build output uses PASS, FAIL, SETUP_ERROR; each scenario must have exactly one evidence record. Missing artifacts or incomplete coverage are failures, never silent passes. Multiple conditions for the same fault are case variants, not unique root causes. Results must be analyzed, and a failed setup or test harness must not be labeled a solver defect.

Additional required work, not yet delivered: actual Forge events (including transformed/dead/replaced entity contacts, pistons, explosive block destruction, multiblock changes, real chunk ticket eviction, multiplayer/dimension lifecycle and Create/IE/HBM adapters), actual historical saves, randomized 100,000 sequence campaign, and 1 million accumulated ticks. Prior disposable fresh and migration jobs failed; do not use player world. Preserve original 39 + 8 observations and regression gates. No changes to this candidate solver until results are captured.

[CI run 50524913235](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50524913235).
