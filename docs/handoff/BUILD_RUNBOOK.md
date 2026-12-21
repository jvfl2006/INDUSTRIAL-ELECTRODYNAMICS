# Build, reproduce, package and deliver
Verified against code snapshot 968660d410117c4ea85c3036331f2e635cbd5f44 (prior handoff b886a4b).
## Environment
Minecraft 1.20.1, Forge 47.4.28, Java 17, Gradle 8.8 installed externally (no checked-in gradlew), Python 3, FFmpeg. ForgeGradle [6.0,6.2), official mappings. Create 6.0.8-289, Ponder 1.0.91, Flywheel 1.0.5, Registrate MC1.20-1.3.3, MixinExtras 0.4.1, EJML 0.44.0 four modules core/ddense/dsparse/simple, JUnit Jupiter 5.10.3. Exact versions build.gradle and gradle.properties. mods.toml Forge/Minecraft/Architectury mandatory, Create optional. No mandatory Power Grid or HBM in metadata. HBM optional reflection/API, stubs compiled separate but never bundled. solver-lab sources are INCLUDED through sourceSets.main/test; not dead sample code. Preserve PowerGrid attribution under META-INF/licenses/PowerGrid.

## Local commands (reproduce workflow, not evidence run in this docs turn)
```sh
git status --short --branch
git rev-parse HEAD
java -version
gradle --version
python3 tools/generate_electrical_audio.py src/main/resources/assets/industrialelectrodynamics/sounds
gradle --no-daemon --max-workers=2 --console=plain test --tests '*IcsSignalBusTest'
gradle --no-daemon --max-workers=2 --console=plain jarJar reobfJarJar
```
Run exact relevant tests (see workflow): build generates arc/Leviathan audio, meshes and part textures via processResources; FFmpeg required. On Windows use installed gradle and python appropriate to scripts. Dependencies require network/cache; do not fake compilation in restricted environment. `gradle runClient` / `gradle runServer` verifyStandaloneRuntime guard and launch Forge; configure separate game directory/world, mods and accepted EULA where applicable. Test actual HBM version separately. Don't use stubs as HBM runtime.

Primary workflow .github/workflows/ied-173-renewed.yml branch trigger; targeted rescue tests -> jarJar reobfJarJar -> archive CRC/metadata/core classes/EJML/stubs absence -> dist artifact. Separate audit job runs ReliabilityBaselineTest and ReliabilityExpandedAuditTest, verifies 39 IED_REL_CASE lines, exactly one SAFE A07 and no UNSAFE. The A07 expanded test uses a current-contract oracle; historical source and rationale are recorded in [2026-12-21-grounded-audit-correction.md](2026-12-21-grounded-audit-correction.md). Build job and audit have independent conclusions. Current artifact glob includes 173-renewed.2-candidate.6.1; if changing version lineage update matching verification narrowly, do not remove archive checks. Build name includes mod_version, CI run number and attempt, plus native-candidate and -all.jar. CI run ID is different from GITHUB_RUN_NUMBER.
Verify ZIP integrity, META-INF/mods.toml version, jarjar/metadata.json, nested EJML modules, no com/hbm_m classes, correct reobfuscated archive, SHA256, size. Deliver actual Actions artifact only when successful and available; preserve evidence artifact/CI run link. Do not deliver dev JAR or rename another build as newer.
## Diagnostics and evidence
Tests under src/test/java and solver-lab/src/test/java. Fixture sources tools/fixtures/ DeepSaveFixture, DeepChunkFixture, CheckpointCrashTest, patches; actual fixture entry paths in workflow. tools/regression_report.py, verify_independent_jar.py, audit_legacy_linkage.py and verification tools are read/test tooling; scripts/ has subsystem assets/Leviathan checks. build/test-results/test XML, build/reliability-baseline.tsv, uploaded artifacts. Historical / current contract separate. 
Check current branch CI with GitHub Actions UI or official API (authorized): GET /repos/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs?head_sha=SHA, /actions/runs/RUN_ID/jobs, /actions/runs/RUN_ID/artifacts. With gh installed and authorized: gh run view RUN_ID --repo jvfl2006/INDUSTRIAL-ELECTRODYNAMICS; gh run download RUN_ID --repo jvfl2006/INDUSTRIAL-ELECTRODYNAMICS -n ARTIFACT_NAME. No credential sharing. Check expiration before claiming file available. 
## Command discovery (verified source literal prefixes, not complete usage)
LabCommands /ied root, /ied cables, /ied contacts, /ied hv status, /ied material POS, /ied source POS ...; source controls creative permission. EmbeddedSolverCommands /ied engine world status, /ied engine live, /ied engine recover confirm (mutating; permission 2). ElectricalApiCommands /ied api status and source branches; DeviceApiCommands terminal/device/cables/graph; RuntimeApiCommands meter/events start/stop; IedRorAdminCommands ror inspect/enable/disable permission 2; ICS tree inspect/history/archive/events/after/alarm/ack. Inspect LabCommands wiring and Brigadier syntax for full argument paths and permission. Do not give guessed recovery commands. Use read-only first.
## Resource registrations
Use LabRegistry, GeneratorRegistry, MechanicalRegistry, LeviathanRegistry, ElectricalMaterialRegistry and package-specific registrations, gradle generated families, actual lang JSON, assets and datapacks. Registry ID is compatibility contract. Check dedicated-server class loading, no client-only class referenced in server init. If creating build, keep increment unique; if only updating docs, no version change.
