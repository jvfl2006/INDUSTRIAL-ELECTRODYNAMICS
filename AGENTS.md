# Industrial Electrodynamics — maintainer instructions
Read docs/project/HANDOVER.md first, then all docs/project records and relevant existing technical docs. These instructions apply to humans and automated contributors.
- Preserve full mod functionality, registry IDs, assets, interfaces and existing worlds. Never replace the full mod with a limited prototype.
- Functional pre-migration baseline: build-129.3-cable-render, f4672ab62da3ae3c7b5cd8a9f94511d7bb1c0b5c. Working branch is build-130-consolidation; not the baseline.
- Verify actual source, commits, CI and test output. Distinguish implemented, tested, reported, planned and unknown. Never claim a build or test ran without evidence.
- Native engine must ultimately activate automatically, no manual JVM flags or silent fallback; PG optional compatibility only. Do not switch live ownership until migration and persistence are verified.
- Keep one authoritative simulation per circuit; no double energy integration. Chunk residency is not topology deletion.
- Preserve experimental branches. Do not force push, delete history, or overwrite baseline.
- Update HANDOVER, MIGRATION_STATUS, TEST_HISTORY, BACKLOG and DECISIONS as applicable with every build. Record exact commit, test commands/results, blockers and intentional behavior changes.
- User-facing help and interfaces should support pt-BR and en-US. Keep realistic physics accessible, avoid needless gameplay bureaucracy.
- Laboratory is not a required deliverable. HBM is outside initial scope. Do not add new features during ownership migration unless necessary.
- Follow docs/project/MIGRATION_EXECUTION_PLAN.md for grouped migration and exit gates; consult PG_DEPENDENCY_INVENTORY.json. Keep PG installed until static and behavioral preflight gates are met. No no-PG startup before then. Do not claim complete independence from partial layer checks.
