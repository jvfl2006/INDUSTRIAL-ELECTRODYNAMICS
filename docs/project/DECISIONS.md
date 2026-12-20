# Decision record
1. Realism and education over generic FE-only simulation; FE interoperability remains a boundary.
2. HBM excluded initially; focus on PG/IE and native electricity.
3. User authorized GitHub development; preserve experimental versions and tested behavior.
4. Own API/solver/topology required due to chunk residency, long lines, physical cable control, numerical control and autonomy. License reviewed by owner for mathematical engine reuse; maintain attribution and verify actual license obligations before redistribution.
5. 129.3 official functional baseline; 129.14 implementation base; 130-native limited prototype; consolidation preserves full mod.
6. Automatic engine activation, no manual flags required for normal operation, no silent fallback; do not claim complete independence prematurely.
7. Lead-acid first complete chemistry before adding others; large industrial battery sizes; practical UI and measurement without unnecessary wear.
8. Physical consequences universal, not Tesla-only; floating single wire not automatically a shock.
9. Documentation is durable project memory; record uncertainties, failed tests and rationale, not just successes.

### Consolidated migration execution
Group by shared dependency boundaries and equipment families, with a single comparative regression checkpoint per coherent batch. User requests no early no-PG boot; retain mandatory dependency until the documented preflight gate. Track implementation, executed tests and actual gameplay separately. See MIGRATION_EXECUTION_PLAN.md; do not treat direct-reference count as functional completion.

### UHV laboratory geometry

The rated divider uses separated terminal bays and the existing game arc
model, as validated against the physical world in run 48202860819.
Existing compact dividers retain their state and solver behavior. The
wide-span lab source shares the programmable source's model, settings and
protection. See the [UHV expansion checkpoint](../uhv-expansion-checkpoint.md).

## Portable ROR 172.62
- Preserve HBM Modernized native RTTY channel protocol rather than invent another radio subsystem. Portable remote sends numeric 0/15 by direct optional runtime bridge; HBM is not bundled.
- Store last requested state by exact channel and dimension in SavedData; continuously re-publish only configured channels, with cap 256 per dimension, server-side item validation and cooldown.
- Do not force-load chunks implicitly, and do not represent re-synchronization after reload as immediate operation of unloaded machinery. No cross-dimensional radio by default.

## 172.63 handheld ROR multi-channel
- Operator can store a bounded list of channel keys on the item; client may request operations only on names in that list, except adding new valid ones. All authoritative power is server-owned per dimension.
- Remove/unpair is distinct from switching OFF, avoiding accidental shutdown of automation controlled from another handheld. Original HBM and preexisting 172.62 ledger untouched.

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

## 173 Renewed.2 candidate.2 — owner watchdog and fixed-earth scheduling

Production commit ea5cdaf7ebd6519822f5a48f2ee1bbc0ac1e4097, isolated dev/ied-173-renewed-2, based exclusively on candidate.1 and the 172.69/Rescue.2 lineage. Fixed earth is a zero-potential MNA reference; remove its artificial union of independent components, but retain finite electrode/source resistances, physical cables, mesh/metal, winding/generator and transient links. Synchronous owner calls now have a provisional 200 ms deadline; an overdue or interrupted call revokes the old owner, rejects rather than fabricates a result, and coordinator restores accepted checkpoint including reserved FE. Detached edits use the same provisional deadline, including synchronous waits. Old worker cleanup is queued without joining; staged commands on revoked owners cannot execute. Actual already-running commands may still consume resources until they return: full per-island ownership, explicit write sets, bounded retired-owner accumulation and fair scheduling remain open. Synchronous overall recovery includes checkpoint reload, so 200 ms is the wait budget, not a proven hard cap on the whole coordinator path. No automatic bypass of safety or energy accounting; no JAR release.

Candidate.1 supplemental CI 50569426258: recovery-specific 7 SAFE / 1 UNSAFE (R08); recovered dimensions passed; existing native regression 67/76 pass, 9 fail; disposable fresh Forge failed "broken core remained active"; migration timed out (exit 124). Candidate.2 local isolated production-worker class compiled with Java 21 targeting 17 against grid/logging stubs, 20/20 real latch timeout/revocation/cleanup checks, max observed wait 203 ms; not an integrated Forge test. CI pending: 50570626107 build and unchanged 39-case audit; 50570626058 unchanged 1250 matrix; 50570626063 original eight additional faults, recovered dimensions, native regressions, fresh/migration disposable worlds. Added Renewed2OwnerIsolationTest with independent finite earth circuits plus exact expected current before/after fault and restart; real metal coupling; stalled synchronous and detached worker. Existing tests that require artificial earth group or normal return from timed-out arbitrary command are preserved verbatim; they may report failures from changed semantics, not silently counted as passed. Stalled edit immediate admission checks remain open: cannot guarantee parallel arbitrary mutations without partition/write sets. No full environment or performance validation claimed yet.
