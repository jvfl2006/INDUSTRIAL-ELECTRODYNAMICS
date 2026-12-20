# Backlog (historical requests, verify current implementation)

The [UHV expansion checkpoint](../uhv-expansion-checkpoint.md#acceptance-gates)
tracks the open expansion items on the AC development branch.

Priority now: topology ownership, persistence, regression automation, equipment migration, no-PG launch. No new content until foundation stable.
- Cables: own physical entities/terminals/connectors, render state after burn, temperature resistivity, grounding, TOP own data, geometry and long-distance persistence.
- Arcs: universal voltage-based inception/extinction, intelligent paths, weather thresholds, corona, step voltage, PPE, entity contact; switch rod 3D render and thermal limits, eliminate unrealistic low-voltage long arcs.
- HV arrester: bottom terminal accessible, remove meaningless open/close UI.
- Fuses: multiple current ratings, I²t, compact 1x1x1, coordinate source protection.
- Resistors: industrial values/powers, remove floating bars and copper intersecting fins, own UI, 100% damage after failure.
- Lead-acid: dynamic 2D cell architecture, series/parallel, plates, thickness, separators, spacing, electrolyte, dimensions, zoom/cell selection/cutaway, diagnosis; open editable vs closed case models, red positive black negative; large cases beyond 2x2x2; short failure; charger energy/efficiency UI.
- Transformers: compact and modular matching UI, large structures up to 10 blocks/550 kV envisioned, verify load stability and terminals.
- DM300: handheld clamp meter, selector wheel, readings without GUI, visible probes, position/size polish, no battery/wear bureaucracy, advanced model later; network meter, TOP integration, press ~ for help (verify binding).
- Substations/transmission: industrial scale, identity audit, legacy tags temporary, pórticos, isolators, busbars, disconnects, grounding rods, animation and thermal checks.
- Audit models, textures, GUI, animations, terminal placement, inventory, recipes, TOP, localization. In-game tutorials and commands. Local automated test world/bridge; external remote tooling deferred. HBM deferred. Preserve FE/IE compatibility.

## Portable ROR 172.62 follow-up
- Real-world acceptance on HBM Modernized beta.2: original Receiver torch in each face orientation, distance, same-channel fanout, simultaneous transmitters, unload/reload, world restart, multi-dimension, client and dedicated server.
- For genuine remote actuation while receivers are physically unloaded, explore a separate **explicit**, bounded and permissioned Forge chunk-ticket feature. Current implementation only persists/replays desired state; no silent chunk loading.

## 172.63 multichannel handheld follow-up
- GUI functional verification in a real graphical Minecraft client, especially scroll, edit focus, non-English localization and dual-hand operation.
- Server startup with and without HBM, RTTY receiver signal tests for multiple channels and independent ON/OFF, rollback test on old saved world, cross-world state separation.

## Native engine overhaul — incomplete 172.69 development checkpoint
See [implementation evidence](../engine-overhaul/IMPLEMENTATION_STATUS.md). No production candidate or migration/ownership change; baseline 033ca4a preserved.

## 173 Renewed.1 — isolated reliability candidate (2026-12-19)
Base: exact 172.69 commit 161cdfde0bf73be7bbabbe5b5826400406fbdf26. No previous 173 source or DC-DC additions. Numerical rejection retries the rolled-back island on the next tick; topology edits clear obsolete suspension; unexpected runtime numerical exceptions are routed to the island rollback. Coordinator restores the last accepted frame plus FE ledger reservations after an authority exception; retired worker is not joined by recovery. A five-second deadline applies to pending edit/interval futures, not all synchronous owner calls. Edit acknowledgements and stale environmental inputs no longer globally fail authority. A valid current graph can load after a historical failure or invalid initial snapshot (raw initial retained; late legacy stub import fenced); live retirement metadata is ignored. Candidate only: shared-Earth grouping, truly unreadable current checkpoints, world reconciliation and worker stalls at the 200 ms audit threshold remain unresolved; no assertion of complete isolation or release readiness. Both unchanged original audit suites run in CI; require all 39 observations SAFE before release. Full native Forge fixture not yet validated. JAR artifact is internal until gate and world lifecycle tests pass. No physics features added.


## 173 Renewed.1 DC-DC rescue — isolated emergency branch
Base 3d4a6e1c349559f757b6664dccbe3e9e0a8130d3. Only experimental dc_dc:COMPACT and dc_dc:INDUSTRIAL device records and their incident edges are removed before authority decoding; current removed cable UUIDs are retired; original authority file backed up before atomic replacement after candidate validation. No converter implementation or solver overhaul. Tests added for both ratings, independent circuit progression, save/reload, exact original backup and refusal of unrelated invalid data. CI pending; actual player save untested. Keep full world backup; old missing registry blocks/items are not restored. Known Renewed.1 failures remain. This is an emergency rescue candidate, not Renewed.2 or general release.


Rescue.1 CI 50537275642: Java compilation succeeded; 2 of 3 focused tests passed, real file backup/reload failed at first recovery assertion. No JAR produced. Rescue.2 initializes Minecraft version metadata explicitly in standalone JUnit (suspected missing bootstrap in existing atomic writer), retains all assertions, and exposes logs/XML for diagnosis. No production behavior changed from rescue.1; CI pending. Full Renewed.1 audit remains separately red for known failures.


## 173 Renewed.2 candidate.1 — first containment batch
Base rescue.2 fb7f2f1a9bc933ec7b985171f92c0b327212557e (user reported world recovered). Keeps converter IDs unregistered and the narrow rescue. Adds strict-first structural record recovery with original-file backup, raw rejected-record archive, blocked device UUID fence and retirement of incident invalid cables. Exact duplicates deduplicate; conflicting identities, unreadable envelopes, ambiguous records and residual invalid graphs fail closed. Does not invent state or alter FE/inventory receipts. Local LinkageError containment during numerical intervals and cancellation callbacks; rejected edit with changed checkpoint rolls back to accepted state instead of publishing. Unrelated runtime validation failure without any RF devices retains numerical frame; RF cases still fail closed. Synchronous owner deadline change deferred: timeout without fencing the in-flight command is unsafe. Shared earth and worker scheduling independence remain open, as do real world tests and full regressions. All original 1250 scenarios copied byte-for-byte from test source 24ec5eb6; independent evidence and build gates retained. Candidate not a player release; CI pending.

Candidate follow-up: model factory validates unknown device kinds (terminal count alone defaults to two); exact obsolete DC-DC IDs remain solely handled by the dedicated rescue. Owner-call timeout not shipped without generation fencing.


### Candidate.1 confirmed evidence
Exact production commit 257c8472b94360b021341614ed1b3af5461dd95e. CI 50568895169 build success; 5 focused recovery tests (DC-DC 3, record recovery 2) passed; original 39 audit observations: 36 SAFE / 3 UNSAFE (held worker #07 twice, shared-earth A07 once). Full unchanged 1,250-case suite CI 50568895188 after retry for Maven 429: 1,230 PASS / 20 FAIL, no missing or setup errors. 140 of previous 150 failures now pass; 10 held-worker variants remain. 10 new dimension-proxy assertions expect entire damaged owner to be unhealthy (invalid-other-save), contradictory to persistence recovery; do not relabel as pass without supplemental validation. New test-only branch test/ied-renewed2-validation commit bf64d2bbeddaf3ddebeb0fac3af6da369d7b6c00, run 50569426258, adds stronger recovered-owner and independent-owner energy assertion without changing original suite, repeats original 8 recovery, 76 native and real Forge lifecycle gates. Pending. No claim of complete atomicity (rejected durable edits roll back via coordinator; independent scheduling/leases still pending), full domain separation, or safe release. Need partition scheduler respecting coupled earth, topology joins, FE receipts and stale generation fencing; no blanket timeout or fake progression. 100k randomized sequences, million ticks and real gameplay edge cases remain open.
