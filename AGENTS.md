# IED — standing instructions for maintainers and coding agents
## Before taking any action
1. Resolve actual branch HEAD and inspect clean/dirty state. Work on `dev/ied-173-renewed-2` unless owner explicitly changes direction. Default main and old build-130-consolidation references are historical. Read `GEMINI.md`, `docs/handoff/START_HERE.md`, and relevant modules in the handoff; follow nearest nested instructions if present.
2. Read user request literally; distinguish investigation, planning, source edit, compilation, release and world repair. Do not do extra work outside authorized scope. Communicate in Brazilian Portuguese. Don't claim unobserved results.
3. Locate source, tests, resources, registration, persistence, networking and CI using the repository map and actual call graph. Check old docs against the source. Never replace working systems with incomplete prototypes.

## Nonnegotiable invariants
- Preserve saves, stable registry IDs, UUIDs, NBT, cable/terminal identity, structures, translations and existing features. Preserve one authoritative simulation per circuit. Chunk residency is not topology removal. No duplicate energy accounting.
- No dimension-wide or indefinite solver shutdown as normal response to localized failures. Local recovery/retry, bounded work, generation-fenced publication; preserve legitimate energy and damage semantics. Do not hide faults, disable protection indiscriminately or fabricate samples.
- 172.69 exact code is recovery comparison baseline. Never import discarded experimental 173 DC-DC devices. No destructive reset, delete save, force push, history rewrite or branch deletion. Repair against cloned disposable world first.
- Native-only runtime: do not silently reintroduce Power Grid dependency, switch ownership or add new dependencies. Preserve optional integrations' absence behavior. HBM work now in scope; earlier "HBM outside scope" is superseded. Do not copy third-party assets or bypass license requirements.
- ROR/UI work must not touch numerical solver. No OpenComputers or custom programmable blocks unless owner explicitly requests. Keep HBM native torch RTTY separate from read-only virtual named telemetry.
- Keep test history intact. A passed build is not a passed audit. No green-by-deleting-tests, fake metrics, smoke-test inflation or claim that proxy equals actual Forge. Distinguish exact baseline, current contract, historical test, unit, game, user report, planned and unknown.
- Java 17, installed Gradle 8.8, current checked-in scripts/workflows. Version uniquely for functional builds, record build SHA and run/job/artifact. Prefer targeted tests; no pointless compute/polling.
- Preserve Portuguese/English localization, industrial aesthetic and practical UI. Keep server authority on packet validation; no client trusted measurements.
- Maintain docs with each meaningful change: dated checkpoint, exact commit, changed paths, evidence, remaining gaps. See `docs/handoff/MAINTAINER_PROTOCOL.md`. Do not expose personal/secret data.
Original instructions retained at `docs/historical/pre-handoff-AGENTS.md`; historical migration constraints remain useful context but obsolete branch and scope instructions do not override these rules.
