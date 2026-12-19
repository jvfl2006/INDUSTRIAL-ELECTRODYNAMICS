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

## Confirmed completion — 1250 distinct scenario IDs

[Workflow 50524913235](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50524913235). Exact source gate passed. 1250/1250 unique records after retrying only performance (initial Maven HTTP 429; retry job 155899822376 passed 60/60). **1100 PASS, 150 FAIL, zero missing and zero SETUP_ERROR.** Strict release gate remains red.

| Group | PASS | FAIL |
|---|---:|---:|
| concurrency | 80 | 40 |
| dimension-proxy | 80 | 0 |
| environment-proxy | 100 | 0 |
| integration-proxy | 100 | 0 |
| machine | 120 | 0 |
| migration-synthetic | 35 | 15 |
| numeric | 135 | 15 |
| performance | 60 | 0 |
| persistence | 40 | 80 |
| recovery | 100 | 0 |
| residency-proxy | 100 | 0 |
| topology | 150 | 0 |

Failure families: numerical LinkageError escaped (15); after-mutation rejection leaves deletion (10), validation drops healthy interval (10), cancellation LinkageError escapes (10), held edit prevents independent progress (10); invalid device type, state missing, duplicate device/cable, nonexistent cable terminal, nonfinite cable resistance, wrong retired cable/master tag types (10 each). Migration variants: unknown device (5), malformed retirement tag (5), malformed diagnostic tag (5). Counts are case variants, not 150 unique bugs. For total unreadable envelopes, raw preservation and refusal to invent topology are tested separately, not silently treated as viable recovered worlds.

The other 1100 approved scenarios are not proof of game-wide isolation. Shared earth immediate propagation remains known from previous audit A07. Existing 39+8 fault tests and regression evidence remain mandatory. Residency, FE boundaries, environmental contacts and separate native owners are proxies; actual Forge entity, chunk and multiplayer scenarios are outstanding. Load group is liveness over 8 intervals with measured durations; no claim of benchmark superiority. Synthetic migration does not validate all historical world files. 100,000 random sequences and one million ticks are not yet executed. No production code modified.
