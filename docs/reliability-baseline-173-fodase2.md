# Reliability baseline — 173.fodase.2

Production commit: `55b387b8c7c92126837affe96856395eedcbb9b0`. Reference: `161cdfde0bf73be7bbabbe5b5826400406fbdf26` (172.69).
No production source or packaged JAR was changed. Tests only.
CI evidence: https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50514758489

The fault matrix uses two energized independent DC circuits. SAFE means the specified invariant held for the injected scenario; UNSAFE is a reproduced defect, not a test infrastructure error. A successful CI job is not a safe product. Preserve these observations when repeating on a future production commit.

| Case | Observation | Result |
|---|---|---|
| 01 unknown type | rejected, unrelated delivered J 28.5138 -> 57.0258 | SAFE |
| 01 DC-DC COMPACT | LabKind enum mismatch; unrelated J frozen 28.5138 | UNSAFE |
| 01 DC-DC INDUSTRIAL | LabKind enum mismatch; unrelated J frozen 28.5138 | UNSAFE |
| 02 panel | injected apiPanel exception; owner unhealthy | UNSAFE |
| 03 resident publication | injected server accepted callback exception; owner unhealthy | UNSAFE |
| 04 numerical residual | faulty island suspended, independent island not suspended | UNSAFE |
| 05 join | previously independent island suspended upon join | UNSAFE |
| 06 worker exception | native solve exception; owner unhealthy | UNSAFE |
| 07 held worker | no accepted tick or independent energy increase during externally bounded 200ms stall | UNSAFE |
| 08 mailbox | cap 256, graceful rejection at 257, independent energy advances | SAFE |
| 09 removal during pending | stale removal rejected, unaffected energy advances | SAFE |
| 10 view lifecycle | eight component-level unload/reload and stale lease checks | SAFE (component only) |
| 11 cable transactions | split, merge, rollback and independent island test | SAFE (component only) |
| 12 invalid footprint | malformed footprint parser rejected; unrelated energy advances | SAFE (parser only) |
| 13 late FE replay | mismatch; owner unhealthy | UNSAFE |
| 14 invalid checkpoint | bad component type quarantines authority | UNSAFE |
| 15 persisted authority failure | loaded owner still unhealthy; no independent advance | UNSAFE |

17 observations: 11 UNSAFE, 6 SAFE. Cases 03, 10, 11 and 12 do not replace full client/Forge testing. Case 07 is bounded so it cannot hang CI. Case 01 and 15 were also reproduced previously in the dedicated Forge DC-DC fixture run https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50512281924 .

## Case 16: existing identical workload and energy balance tests

64 islands; 128 devices; 128 cables; 128 substeps; 20 samples after warmup.

| build | Median ms | p95 ms | Max ms | Energy balance |
|---|---:|---:|---:|---|
| 172.69 | 14.382 | 22.903 | 26.536 | AC/DC pass |
| 173.fodase.2 | 10.243 | 15.713 | 16.388 | AC/DC pass |

Timing is diagnostic across separate CI runners; not a controlled same-host performance guarantee.

## Repeat requirement

Keep the same test sources, run against the corrected production snapshot without changing expected safety invariants. Collect every observation even if a case is unsafe and fail the release gate on any UNSAFE, missing case, JUnit infrastructure error, or unexplained energy regression. `IED_REQUIRE_SAFE=1` can assert each reported result, but for a full diagnostic sweep use report mode and check all records afterwards. Do not treat the green reproduction CI job as release approval. Full Forge lifecycle is a separate CI job; final milestones must be checked in its log. A client GPU/render exception is not tested by the current server-only case.
