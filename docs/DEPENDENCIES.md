# Dependencies

Use the exact baseline first, then report any version deviations.

| Component | Baseline |
| --- | --- |
| Minecraft | 1.20.1 |
| Java | 17 |
| Forge | 47.4.28 |
| Create | 6.0.8 (development Maven build 6.0.8-289) |
| Architectury API | 9.2.14, Forge |
| Create: Power Grid | 0.6.2, Forge |
| Industrial Electrodynamics | Alpha 7, build 114 for the initial test round |
| Gradle (source builds only) | 8.8 |

Sources: [mod metadata](../src/main/resources/META-INF/mods.toml), [Gradle configuration](../gradle.properties), [build script](../build.gradle).

- [Power Grid pinned release](https://modrinth.com/project/eWiBLJ9R/version/CBWW1upo)
- [Architectury pinned release](https://modrinth.com/mod/architectury-api/version/1MKTLiiG)
- [Create](https://modrinth.com/mod/create) — select 6.0.8 for Forge 1.20.1.
- [Forge](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.1.html)

The development build uses Ponder 1.0.91, Flywheel 1.0.5, Registrate MC1.20-1.3.3 and MixinExtras 0.4.1 in Gradle. Do not blindly install these as separate JARs; follow the runtime dependencies declared by the selected mod distributions. Immersive Engineering and HBM are not mandatory. The One Probe is optional and not a prerequisite.

Do not redistribute third-party binaries. [Previous revision](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/blob/d1fb5e5e6e072385dcb543492b18c867601e7830/docs/DEPENDENCIES.md) contains original integration notes and upstream references.
