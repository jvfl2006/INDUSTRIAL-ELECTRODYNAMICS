# Industrial Electrodynamics

**Experimental electrical and electromechanical simulation for Minecraft Forge 1.20.1.**

![Minecraft 1.20.1](https://img.shields.io/badge/Minecraft-1.20.1-green) ![Forge](https://img.shields.io/badge/Forge-47.4.28-orange) ![Status](https://img.shields.io/badge/Status-Closed%20Alpha-yellow)

Industrial Electrodynamics (IED) is an educational laboratory and industrial power-system addon for Create: Power Grid. It explores circuit physics, electrical instrumentation, configurable power equipment and electromechanics through Minecraft. Reproducible tests and independent technical criticism are essential.

## Closed-alpha testing — start here

**The current development branch is [alpha7-tesla](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/tree/alpha7-tesla).** This default branch contains an older implementation; it is not the current test source.

The current test build is **Alpha 7, build 127.1**, from commit [de491ca1d825](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/commit/de491ca1d8254c5f58846d772d519dabb8fe9700). CI completed successfully; full independent physical and in-game validation remains pending.

| Resource | Purpose |
| --- | --- |
| [Build 127.1 — Actions](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/47231612207) | Download the current mod JAR artifact while available |
| [Installation](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/blob/alpha7-tesla/docs/INSTALLATION.md) | Exact dependencies and setup |
| [Component guide](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/blob/alpha7-tesla/docs/COMPONENTS.md) | Current equipment and development notes |
| [Physics reference](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/blob/alpha7-tesla/docs/PHYSICS.md) | Equations, model assumptions and numerical boundaries |
| [Test protocol](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/blob/alpha7-tesla/docs/TESTING.md) | Reproducible circuits with theoretical references |
| [Changelog](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/blob/alpha7-tesla/CHANGELOG.md) | Development history |
| [Roadmap](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/blob/alpha7-tesla/docs/ROADMAP.md) | Planned work |
| [Report an issue](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/issues/new/choose) | Bugs, physical discrepancies and suggestions |

**Latest tested CI artifact:** `industrial-electrodynamics-0.5.0-alpha.7-tesla-dev.127.1-47231612207-1`. Open the Actions run, sign in with repository access if required, download the artifact ZIP and extract the JAR. The artifact is retained until March 3, 2027 (unless removed earlier). This is a development build, not a published release.

The active branch includes programmable AC/DC sources, passive components, block instruments, the portable DM-300 clamp multimeter, transformers, three-phase equipment, power conversion, protection, cable profiles, infrastructure, lead-acid battery construction and charging, and modular Tesla coils with experimental discharge models.

These are game-scale models, not a certified engineering or electrical-safety simulator. Use a separate test world and matching versions. Keep backups. No public redistribution is authorized; project license is pending. IED is independent of the third-party dependency authors.

## Repository layout

- `main`: historical source snapshot and project landing page.
- `alpha7-tesla`: current development and closed-alpha documentation.
- `alpha6-development` and `develop`: earlier development branches, retained for reference.

For the original default-branch README, see [historical revision](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/blob/76c7b832cec6a8b522b32fc83e9b3b48bc7f7273/README.md). The documents on this branch describe older snapshots; use the linked active-branch guides for testing.
