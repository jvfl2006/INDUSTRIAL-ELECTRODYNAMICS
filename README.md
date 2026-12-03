# Industrial Electrodynamics

**Experimental electrical and electromechanical simulation for Minecraft Forge 1.20.1.**

![Minecraft 1.20.1](https://img.shields.io/badge/Minecraft-1.20.1-green) ![Forge](https://img.shields.io/badge/Forge-47.4.28-orange) ![Status](https://img.shields.io/badge/Status-Closed%20Alpha-yellow)

Industrial Electrodynamics (IED) is an educational laboratory and industrial power-system addon for Create: Power Grid. It explores circuit physics, electrical instrumentation, configurable power equipment and electromechanics through Minecraft. Development is AI-assisted; reproducible tests and independent technical criticism are essential.

## Closed-alpha testing — start here

**The current development branch is [alpha7-tesla](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/tree/alpha7-tesla).** This default branch contains an older implementation; it is not the current test source.

The initial test baseline is Alpha 7, build 114, from commit [d1fb5e5e6e07](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/commit/d1fb5e5e6e072385dcb543492b18c867601e7830). CI completed successfully; independent physical and in-game validation are still pending.

| Resource | Purpose |
| --- | --- |
| [Build 114 — Actions](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/46967923734) | Download the original artifact while available |
| [Installation](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/blob/alpha7-tesla/docs/INSTALLATION.md) | Exact dependencies and setup |
| [Component guide](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/blob/alpha7-tesla/docs/COMPONENTS.md) | Current equipment and development notes |
| [Physics reference](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/blob/alpha7-tesla/docs/PHYSICS.md) | Equations, model assumptions and numerical boundaries |
| [Test protocol](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/blob/alpha7-tesla/docs/TESTING.md) | Reproducible circuits with theoretical references |
| [Known issues](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/blob/alpha7-tesla/KNOWN_ISSUES.md) | Limitations and pending validation |
| [Changelog](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/blob/alpha7-tesla/CHANGELOG.md) | Development history |
| [Roadmap](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/blob/alpha7-tesla/docs/ROADMAP.md) | Planned work |
| [Report an issue](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/issues/new/choose) | Bugs, physical discrepancies and suggestions |

The active branch includes programmable AC/DC sources, passive components, block instruments, transformers, three-phase equipment, power conversion, protection, cable profiles, infrastructure, lead-acid battery construction and charging, and modular Tesla coils with experimental discharge models.

These are game-scale models, not a certified engineering or electrical-safety simulator. Use a separate test world and matching versions. Keep backups. No public redistribution is authorized; project license is pending. IED is independent of the third-party dependency authors.

## Repository layout

- `main`: historical source snapshot and project landing page.
- `alpha7-tesla`: current development and closed-alpha documentation.
- `alpha6-development` and `develop`: earlier development branches, retained for reference.

For the original default-branch README, see [historical revision](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/blob/76c7b832cec6a8b522b32fc83e9b3b48bc7f7273/README.md). The documents on this branch describe older snapshots; use the linked active-branch guides for testing.
