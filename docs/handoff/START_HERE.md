# Maintainer transfer — 2026-12-21
Repository https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS
Working branch: dev/ied-173-renewed-2. Code snapshot: 968660d410117c4ea85c3036331f2e635cbd5f44. This handoff adds documentation only. Read GEMINI.md at root. Root README.md, AGENTS.md and GEMINI.md now agree on active branch; earlier versions archived under docs/historical. Older docs/project/HANDOVER.md remains historical. Default branch main is not active.
## Expanded cross-agent entry points
Read [STATE.json](STATE.json), [MAINTAINER_PROTOCOL.md](MAINTAINER_PROTOCOL.md), [USER_REQUIREMENTS.md](USER_REQUIREMENTS.md), [REPOSITORY_MAP.md](REPOSITORY_MAP.md), [BUILD_RUNBOOK.md](BUILD_RUNBOOK.md), [RELIABILITY_RUNBOOK.md](RELIABILITY_RUNBOOK.md), [INSTRUMENTATION_ACCEPTANCE.md](INSTRUMENTATION_ACCEPTANCE.md), [EVIDENCE_LEDGER.md](EVIDENCE_LEDGER.md) and [VERSION_LINEAGE.md](VERSION_LINEAGE.md) as relevant. Snapshot manifests in inventory/ cover every tracked blob at the prior handoff before this expansion.
## Read in order
1. [Project and history](PROJECT_CONTEXT.md)
2. [Architecture and solver](ARCHITECTURE.md)
3. [Equipment and integrations](COMPONENTS.md)
4. [Radio and panels](REDSTONE_OVER_RADIO.md)
5. [Testing and build](TESTING_AND_BUILD.md)
6. [Open work](ROADMAP.md)
7. [Exact source inventory](SOURCE_INDEX.md)
Then consult linked original technical docs and actual code. This is a navigation and continuity package, not a complete line-by-line audit. Historical user reports are distinguished from CI evidence.
## Current state
Latest version from gradle.properties: 0.5.0-alpha.8-integrated-collector-ror.173-renewed.2-candidate.6.1-ror-registry.1-linktool.2-multipanel.1-linktool.3.
CI run 50728652735: build job 156537203081 SUCCESS (targeted rescue tests, reobfuscated JAR with EJML, archive check, artifact upload); audit job 156537202877 FAILURE (unchanged 172.69 fault suites and SAFE gate). Deep comparison 50728652802 also failed; real Forge save run 50728652767 passed all five cases, recovery audit 50728652764 and chaos 50728652746 failed, stability 50728652757 still had restart jobs running at inspection. See EVIDENCE_LEDGER.md for precise split. Do not infer root causes without logs. Latest source is an internal candidate, not certified release.
Immediate priority before handoff: refine existing universal link tool and virtual ROR channels/panels. OpenComputers and custom programmable blocks explicitly deferred. Preserve electrical solver. User has reported their simulated RBMK plant, four Leviathan turbines and excitation system operating; not a formal acceptance test. Latest LinkTool 3 was not yet tested by user in graphical client.
