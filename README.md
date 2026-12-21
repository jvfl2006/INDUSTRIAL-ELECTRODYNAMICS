# Industrial Electrodynamics (IED)

Experimental industrial electrical and electromechanical simulation for Minecraft Forge 1.20.1. Closed-alpha maturity: not a real-world electrical engineering or safety design tool.

## Where development actually happens

**Working branch: [dev/ied-173-renewed-2](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/tree/dev/ied-173-renewed-2).** The default branch and historical documents may describe older builds. Do not use them to decide current scope.

- [AI maintainer instructions](GEMINI.md) — Gemini, Codex, other assistants.
- [Maintainer rules](AGENTS.md) — persistent rules for humans and agents.
- [Current handoff](docs/handoff/START_HERE.md) — evidence, priorities and detailed navigation.
- [Repository map](docs/handoff/REPOSITORY_MAP.md) — all directory roles, indexed snapshot and history.
- [Build and test](docs/handoff/BUILD_RUNBOOK.md) — actual commands, outputs, evidence.
- [Issue triage and user requirements](docs/handoff/USER_REQUIREMENTS.md).
- [Historical technical documentation](docs/project/HANDOVER.md) — retain, but current rules take precedence.

Current code anchor: `968660d410117c4ea85c3036331f2e635cbd5f44` (LinkTool 3). Package built successfully, historical fault audit failed; no general stable-release claim. See [CI evidence](docs/handoff/EVIDENCE_LEDGER.md). The emergency rollback anchor is exact 172.69, `161cdfde0bf73be7bbabbe5b5826400406fbdf26`, reported functional by owner; a world saved with experimental DC-DC may first need narrow rescue.

## Scope
Native electrical authority, AC/DC and three phase, sources, R/C/L, protection, transformers, batteries, generators, high-voltage infrastructure, measurement, heat and in-game electrical effects. Leviathan steam turbine, Create mechanical coupling, Forge Energy, optional HBM steam and radio telemetry, virtual instrument channels and independent IED monitoring panels. Maturity and real-client coverage differ per family. Experimental 173 DC-DC devices excluded from Renewed; programmable blocks and OpenComputers deferred.

## Build
JDK 17, installed Gradle 8.8 (no wrapper on this branch), Python 3, FFmpeg. Read [build.gradle](build.gradle) and [actual CI](.github/workflows/ied-173-renewed.yml). Pinned dependencies are in `gradle.properties` and `META-INF/mods.toml`. Power Grid is not mandatory in this native-only candidate; Create optional at runtime, Architectury mandatory. HBM is not bundled. Use the reobfuscated `-all.jar` with pinned EJML; check exact artifact and test evidence.

Project license pending / All Rights Reserved per mod metadata. Repository visibility is not permission to redistribute. Preserve third-party attribution. Original older README preserved [here](docs/historical/pre-handoff-README.md).
