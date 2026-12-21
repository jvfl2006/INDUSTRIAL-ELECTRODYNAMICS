# GEMINI.md — machine-oriented entry point (also valid for any AI)
Project: Industrial Electrodynamics (IED). Repository: jvfl2006/INDUSTRIAL-ELECTRODYNAMICS. Active branch: dev/ied-173-renewed-2. Exact code anchor: 968660d410117c4ea85c3036331f2e635cbd5f44. Do not treat this fixed anchor as today's HEAD; refresh before editing.
## Boot contract
- Read [AGENTS.md](AGENTS.md) and [START_HERE](docs/handoff/START_HERE.md).
- Read [machine-readable state](docs/handoff/STATE.json), [repo map](docs/handoff/REPOSITORY_MAP.md), [maintainer protocol](docs/handoff/MAINTAINER_PROTOCOL.md), [user requirements](docs/handoff/USER_REQUIREMENTS.md), then only relevant technical chapters. [Full snapshot manifests](docs/handoff/inventory/) and [source index](docs/handoff/SOURCE_INDEX.md) permit exact path lookup; never guess source paths.
- If you only have chat and no repo write capability, say so and give a verifiable patch or steps; don't claim a push. If local git is available, inspect branch/status/log before editing. If connector only, fetch current SHA and use atomic tree/commit plus expected-ref lease. If user grants a branch change, update state and entry points.
- Current focus: reliability if regression occurs; otherwise existing virtual ROR link tool and IED panels. Do not implement programmable blocks or OC yet. No old 173 DC-DC. Read actual code before following historical notes. Report evidence precisely.
- For every task follow scope -> inspect -> reproduce -> minimal patch -> test -> inspect diff -> commit if requested -> CI/artifact report -> checkpoint. Don't change real player saves without consent. If blocked, state why and what evidence is missing.
- Response language pt-BR. Be straightforward and concrete. User does not want to be the primary fault-injection tester; reproduce programmatically where possible. Do not overpromise. Keep explanations of code decisions and limitations.

## Detailed memory modules
[User requirements](docs/handoff/USER_REQUIREMENTS.md) · [Protocol](docs/handoff/MAINTAINER_PROTOCOL.md) · [Repository map](docs/handoff/REPOSITORY_MAP.md) · [Project history](docs/handoff/PROJECT_CONTEXT.md) · [Architecture](docs/handoff/ARCHITECTURE.md) · [Reliability runbook](docs/handoff/RELIABILITY_RUNBOOK.md) · [Components](docs/handoff/COMPONENTS.md) · [ROR](docs/handoff/REDSTONE_OVER_RADIO.md) · [ROR acceptance](docs/handoff/INSTRUMENTATION_ACCEPTANCE.md) · [Build runbook](docs/handoff/BUILD_RUNBOOK.md) · [Test history](docs/handoff/TESTING_AND_BUILD.md) · [Evidence ledger](docs/handoff/EVIDENCE_LEDGER.md) · [Roadmap](docs/handoff/ROADMAP.md) · [Version lineage](docs/handoff/VERSION_LINEAGE.md).

Never assume this documentation proves all code correct. It is a navigation, intent and evidence record, updated 2026-12-21.
