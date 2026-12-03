# Closed-alpha installation

1. Create a separate Minecraft 1.20.1 Forge 47.4.28 instance running Java 17.
2. Install the exact Forge versions of Create, Architectury API and Power Grid from [Dependencies](DEPENDENCIES.md).
3. Sign in to GitHub with repository access. Open [build 123.1](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/47227510124), download its artifact if available, and extract the mod JAR. If unavailable, request the pinned JAR from the maintainer. Do not install source ZIPs or multiple IED JARs.
4. Place the JAR in the instance's mods folder. Launch and confirm Industrial Electrodynamics appears in the Mods menu.
5. Create a fresh creative world with commands enabled. For multiplayer, use matching builds/dependencies on client and server; server compatibility still needs testing.
6. Find the IED creative tabs. The portable DM-300 is available in the creative catalog; right-click it in inventory to configure, or hold it and press the configured help key. Begin with a programmable DC source, resistor and the existing block meters. Connect the supply and load into a closed loop with appropriate cables, measure across the load and in series as appropriate.
7. Start with the DC test in [Testing](TESTING.md); save and reopen the test world before progressing.

Record the complete filename/version, Forge and dependency versions. Back up saves. A successful CI run is not proof of startup or in-game stability. For problems attach the relevant latest.log or crash report to an issue after removing secrets and personal paths.
