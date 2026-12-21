# Repository navigation for a model with limited context
Ref to inspect: dev/ied-173-renewed-2. Main is default but not live target. Do not move default branch, delete historical branches, restructure Java package or rename resources just to organize docs.

## Top-level tree
| Path | Purpose |
|---|---|
| build.gradle, gradle.properties, settings.gradle | dependency pins, current mod_version, ForgeGradle, sourceSets and packaging |
| gradle/ | scripts/manifests generating equipment families, cabinet/converter/atelier/book assets; NOT a Gradle wrapper |
| src/main/java/io/github/jvfl2006/industrialelectrodynamics/ | game runtime and most equipment; many classes directly in package root |
| src/main/resources/ | Forge metadata, mixin config, language, models/textures/blockstates/recipes/loot/tags/sounds |
| src/hbm-api-stubs/java/ | compile-only tiny RTTY API shape; must not appear in packaged JAR |
| src/test/java/ and src/test/resources/ | isolated tests, fixtures |
| solver-lab/ | embedded canonical engine source and tests compiled into main, original attribution; inspect call graph |
| .github/workflows/ | CI per lineage and subsystem; active Renewed workflow and recovery/stability/chaos/deep/real-save workflows |
| tools/ | Python generators/validators, Java fault and Forge fixtures, diagnostic probes, reporting |
| scripts/ | focused visuals/asset/subsystem tests and Leviathan checks |
| docs/ | historical subsystem checkpoints and manuals |
| docs/project/ | original decision/test/migration/architecture ledger, some old entry points; read chronological status |
| docs/handoff/ | dated current agent memory and evidence, no source changes |
| docs/historical/ | archived entry documents, not active instructions |

Prior handoff recursive tree: 2406 tracked blobs; 603 main Java files, 223 test Java files, 1236 main resource files (includes non-Java files as counted by tree prefix). Full SHA/size/path manifests [inventory](inventory/README.md); source-specific index SOURCE_INDEX.md. Snapshot covers all Git-tracked files, not external mod JARs, private world data, Actions logs, local untracked scratch files or generated build artifacts. No need to load all at once.

## Java package routing
root: main registration, authority, legacy/native devices, cables, generator, UI and network; api: integration interfaces; base: base components; battery: electrochemistry and layouts; client: client classes; compat: compatibility; ics: monitoring, bus, data cable, HBM and virtual link; kinetics/mechanics: shaft coupling; mixin: hooks; persistence: saved record utilities; physics: models and material quantities; turbine/leviathan: assembly, simulated steam, rotors, state and ports; visual: procedural presentation. Names are navigation hints, not claim of current execution.
Find registry by searching `register(`, deferred registers and dynamic variants. Find exact action by root LabCommands and class `tree()`. Find NBT via load/save/serialize/deserialize/codec and SavedData. Find tick hooks via RegisterEvent, SubscribeEvent, LevelTickEvent, ServerTickEvent, actual call sites. Find UI via screens, packet handlers, renderer binding, lang keys; verify server path independent.
Use `git grep -n 'EXACT_SYMBOL' -- src/main/java src/test/java solver-lab` and `git ls-files 'src/main/resources/*'` if local Git available. For connector use manifest paths and fetch_file with branch/commit. Read exact code before assuming a method exists. 
## Original reference routing (read current implementation first)
- Core architecture: docs/project/ARCHITECTURE.md, PHYSICS.md, MIGRATION_STATUS.md, MIGRATION_EXECUTION_PLAN.md, INDEPENDENCE_CHECKLIST.md.
- Evidence: docs/project/TEST_HISTORY.md, REGRESSION_BASELINE.md, REGRESSION_SUITE.md, E1_INDEPENDENT_AUDIT.md, E2_NATIVE_ONLY.md, NATIVE_GAMEPLAY_REGRESSIONS.md; docs/engine-overhaul/IMPLEMENTATION_STATUS.md and diagnostics/REPORT.md.
- Native electrical API: docs/IED_ELECTRICAL_API.md, IED_API_02.md, IED_API_03.md, IED_PERMANENT_GRID_129_11.md, IED_WORLD_BRIDGE_129_12.md, IED_LIVE_ENGINE_129_14.md.
- Converters and protection: docs/ALPHA6-CONVERTERS.md, ALPHA6-INVERTER-STARTUP.md, ALPHA6-INVERTER-PROTECTION.md, ALPHA6-PROTECTION.md, ac-generation-conversion-wip.md.
- Transformers: docs/TRANSFORMER-CONNECTIONS-alpha3.md, TRANSFORMER-CONSTRUCTION-alpha4.md, TRANSFORMER-REVISION-alpha5.md, uhv-expansion-checkpoint.md.
- Generator and mechanics: docs/GENERATOR_131.md, GENERATOR_VISUALS_133_1.md, MECHANICS_132.md, MECHANICS_133.md, urban-electrification-checkpoint.md.
- Batteries: docs/battery-core.md, lead-acid-design.md, lead-acid-visuals.md, lead-charger.md, multichemistry-wip.md.
- Networks, high voltage and effects: docs/LONG_DISTANCE_GRID.md, ied-cables-alpha.md, ied-connectors-and-insulation.md, ALPHA7-HIGH-VOLTAGE-ENGINE.md, ALPHA7-TESLA*.md, ALPHA7-ELECTRICAL-CONTACT.md, substation-*.md, universal-discharge.md.
- Graphics/scale: docs/large-equipment-scale.md, ANIMATION-REVIEW.md, 133.2-audiovisual.md, 172.14-industrial-audiovisual.md, 172.15-arc-acoustics.md, 172.16-cinematic-shader-arcs.md, 172.17-industrial-thunder.md.
- Turbine integration and ICS: docs/leviathan-checkpoint.md, leviathan-steam-hotfix-17259.md, leviathan-oculus-cache.md, ied-ror-17255-hbm-compatibility.md, ied-ror-17256-boxduct-compatibility.md, ied-portable-ror-17262.md, ied-integrated-collector-17265.md, ied-ics-17249..17252-checkpoint.md, docs/project/ROR_VARIANTS_REGISTRY.md, ROR_MULTICHANNEL_V1.md, UNIVERSAL_LINK_V1.md, UNIVERSAL_LINK_V2.md.
For all other documentation use inventory/other.tsv. Old paths and versions remain available in history; never delete for cosmetic cleanliness.

## Registry and resource lookup
Static literal matches from LabRegistry (partial, dynamic families separately): [registry literals](inventory/lab_registry_literals.txt). Locate each actual registry and resources via prefix. Item/block IDs namespace industrialelectrodynamics; match assets/industrialelectrodynamics and data/industrialelectrodynamics. pt_br.json/en_us.json; generated resource tasks may produce assets absent from tracked files. Do not infer full registry from count of PNG/JSON.
