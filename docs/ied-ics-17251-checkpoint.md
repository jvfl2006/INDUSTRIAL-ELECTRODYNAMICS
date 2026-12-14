# Industrial Electrodynamics | IED-ICS 172.51 checkpoint
## HBM 0.3.0-beta.2 integration, matrix rooms and persistent alarm journal

**Status: EXPERIMENTAL CANDIDATE. Not a complete final release or game-tested build.**

Branch: wip-ied-ics-17251-hbm-integration
Base: wip-ied-ics-17250-integration, a2ef2df21693630e892947dd375f759dfbfea05d
Mod version: 0.5.0-alpha.8-ics-experimental.172.51
Platform: Minecraft 1.20.1 / Forge 47.4.28 / Java 17
Minecraft physics: the native IED solver and Leviathan are authoritative. HBM reactor simulation is never copied or driven by a second simulator.

### Verified HBM source and compiled API

The official HBM Modernized v0.3.0-beta.2 release/tag has source commit 67e01d0ec8c11acdfe5887135058d66351ea288f:

- com.hbm_m.api.redstoneoverradio.IRORInfo.getFunctionInfo() returns String[].
- IRORValueProvider.provideRORValue(String name) returns String.
- The advertised values are prefixed with "VAL:". Operations are prefixed with "FUN:" and are never evaluated or called by IED.
- com.hbm_m.blockentity.network.radio.RTTYNetwork.listen(Level,String) returns a RttyChannel with public "timeStamp" and "signal" fields.
- Our HBM compatibility audit downloads the upstream published v0.3.0-beta.2 1.20.1 Forge JAR temporarily in GitHub CI, checks the actual class signatures using javap, and deletes it. The binary is not bundled, vendored or redistributed.
- The upstream release is GPL-3.0-only; IED contains only its own independent bridge implementation.

The compiled interface audit completed successfully in Actions run #49334733116. A later job also checks the public compiled RBMK console field contracts, but *API signatures alone do not prove in-game multiplayer, lifetime, shader or RBMK simulation compatibility*.

### Operator-facing features (172.49 + 172.50 + 172.51)

**Physical blocks (9):**
1. ICS Monitor, with configurable source XYZ/metric and trend chart.
2. ICS Gauge (real numerical sensor readout).
3. ICS Alarm Indicator.
4. ICS Numitron numerical panel.
5. ICS Chart Recorder with only real history samples.
6. ICS Emergency Button (real, server-authorized Leviathan TRIP).
7. ICS RTTY Receiver with a manually configured listen-only HBM channel.
8. ICS Six-Channel Matrix console, each row independently bound to its own target and process variable; server-driven in-world display.
9. ICS Data Cable, physically connected on up to six sides.

All have registered creative inventory entries, model/item/blockstate and loot resources. All nine have vanilla survival crafting recipes. PT-BR and EN-US translations are checked for key parity in CI.

**Read-only measurements:**
- Leviathan actual RPM, governor target, admission opening, mechanical power, trip, maintenance, brake, steam flow, shaft load and relief valve state.
- Existing IED electrical machine native-panel values only when the source solver supplies them.
- Optional Forge Energy and Fluid capabilities of loaded machines, including cross-mod equipment: FE remains FE and tank liquid mB remains mB.
- Optional HBM beta.2 ROR getter values: "hbm_columnheat", "hbm_rodheat", "hbm_flux", "hbm_extraction" and other *actually advertised* VAL:names. The metric name has the "hbm_" prefix on the ICS signal bus and is unitless until validated metadata is available.
- Optional HBM 0.3.0-beta.2 official RBMK console aggregated *existing* 15x15 scan results when a console is configured: "hbm_console_columns" (number of scanned columns), "hbm_console_control_rods", "hbm_console_max_heat", "hbm_console_mean_heat" and "hbm_console_flux". Units remain HBM-native / unitless rather than inventing SI units. This never initiates a new reactor scan or calls HBM's unprotected control methods.
- Optional passive RTTY receiver uses signal name "rtty_value" and original HBM sender timestamp, with stale/invalid handling. It does not invoke RTTYNetwork.broadcast() or any IRORInteractive command.
- Optional published telemetry adapter API for future mods without hard dependencies.

**Data and controls:**
- Typed dimension + position + metric registry, bounded real sample history and quality GOOD/STALE/INVALID/OFFLINE.
- Per-instrument independent HIGH/LOW alarms with hysteresis, acknowledgement and NBT persistence.
- Persistent per-dimension alarm/event SavedData journal, strictly bounded to 1024 transitions, monotonic sequence and cursor-based diagnostics. Unknown/corrupt snapshots are retained for recovery, not erased.
- Physical cable route uses loaded-chunk-only bounded BFS; no automatic chunk loading, with backward-compatible direct links for monitors migrated from 172.49.
- Matrix console uses six independent read targets, round-robin polling and at most one cable route probe per instrument tick; fail closed on disconnected routes.
- Leviathan admin remote SPEED/STOP/shaft-brake/relief/TRIP actions reuse original machine interlocks. All require level-2 permission, machine token and loaded target, clicked confirmation and server checks. The HBM bridge has no remote actuator and no arbitrary radio command sender.

### How to configure

**Individual instrument**
1. Place a monitor/gauge/indicator/numitron/graph/emergency button in the control room.
2. Open with right-click. Link to the **actual machine block entity position** and a published metric. Use /ied ics inspect <machine x y z> to list observed signal keys.
3. For wired mode, run ICS Data Cable from a block adjacent to the instrument to a block adjacent to the target, within loaded chunks; the GUI shows link status.
4. Open Alarm tab and set upper/lower thresholds and hysteresis. Acknowledge a triggered latch there.
5. The monitor's Control tab allows authorized remote Leviathan operations. No control exists for arbitrary third-party ROR functions.

**HBM ROR / RBMK**
1. Install upstream HBM Modernized v0.3.0-beta.2 separately; it is optional.
2. Set the monitor target XYZ to an HBM block entity implementing IRORValueProvider. Select an *advertised* signal, for example "hbm_flux" on a fueled RBMK rod or "hbm_extraction" on a control rod.
3. No fictitious zero is displayed when the getter does not provide a numeric value. The scanner does not forcibly load reactors or alter reactor state.

**HBM RBMK console**
1. Place a working HBM RBMK console with its reactor configured through HBM controls.
2. Point the IED monitor or one matrix channel at the *HBM console block entity position* and choose one of the "hbm_console_*" published readouts. No new HBM reactor control is injected.
3. This is a summarized read-only view. The complete editable HBM 7x7/15x15 operator grid remains unimplemented.

**HBM RTTY**
1. Place "ICS RTTY Receiver", right-click it and enter the exact numeric transmit channel used by an existing HBM radio sender/reader. This creates only a listening endpoint, not a transmitter.
2. Its display will show "rtty_value" only when a fresh numeric signal is available on that channel. Text, unknown channels and out-of-date messages are OFFLINE/STALE.
3. Link an ordinary ICS monitor to the position of the ICS receiver using signal "rtty_value" if remote visualization of that value is desired.

**Six-channel matrix**
1. Place an "ICS Six-Channel Matrix" block and open its GUI.
2. Configure up to six independent source XYZ addresses and metric keys; click Apply for each row.
3. Enable physical cabling for wired access, or use direct/legacy mode. Disconnected slots show OFFLINE, never fabricated values.
4. The in-world matrix renders measured values from each selected server signal and updates on the vanilla block entity packet.

**Server commands**
- /ied ics inspect <pos>
- /ied ics history <pos> <signal>
- /ied ics events
- /ied ics events after <sequence>
- /ied ics alarm high|low <pos> <signal> <threshold> <hysteresis>
- /ied ics ack high|low <pos> <signal>

### Validation matrix

Automated CI:
- Pure unit test classes IcsSignalBusTest, IcsAlarmLatchTest, IcsNetworkRoutesTest, IcsRorSamplesTest, IcsRadioNumberTest, IcsMatrixStateTest and IcsEventLedgerTest.
- CI JSON parsing, blockstate/model geometry sanity, item models, loot, recipes and bilingual key parity via tools/check_ics_assets.py.
- Forge Java 17 compilation, JarJar reobfuscation, one uniquely named versioned candidate JAR artifact.
- Independent HBM beta.2 compiled binary interface verification through GitHub Actions.

Manual acceptance requirements not covered by green CI:
1. Back up a 172.50 saved world; verify no inventory loss or changed IDs on loading 172.51.
2. Place all 9 physical instruments in the game. Test face orientation, block drops, survival recipes, translations and handbooks.
3. Validate display readability at every facing under Oculus + Embeddium + Complementary Reimagined shaders as well as vanilla rendering.
4. Run room stress tests with 50/200/500 panels: FPS, VRAM use, chunk loading and tick time on both integrated and dedicated servers.
5. Validate actual HBM beta.2 numeric ROR telemetry on fueled RBMK channels, control rod and steam equipment. Validate unloaded targets, unloaded dimensions and broken cables.
6. Validate passive RTTY receiver with genuine HBM sender, numeric vs non-numeric payload, channel changes, freshly broadcast values and missing transmission.
7. Test all Leviathan remote operations with shaft brake, maintenance, trip and relief interlocks, near-world-border scenarios, target identity changes and non-admin players.
8. Save/reload with configured alarm latches, active unacknowledged alarms, six configured matrix channels and an event ledger with transitions.
9. Test survival crafting and real GUI input at minimum GUI scale, ultrawide, pt-BR and en-US.

**Unfinished required features for the original broader spec:**
- Complex HBM-specific control consoles, RBMK 7x7/15x15 editing, remote command authorization and complete HBM radio-torch programming.
- Modular multiblock control-room wall systems, PLC-style conditional logic/actuators, animated levers/keypads, full visual refinement and animations.
- Multiplayer permissions beyond admin level 2, configurable access roles, cross-dimensional authenticated networking and server-side automatic alarms/actions.
- Full long-term data historian and persistence of detailed numeric timeseries. Alarm *events* are persisted, but telemetry *samples* remain in a bounded transient cache.
- End-to-end Minecraft runtime/server/shader/performance acceptance tests.

**Release gate:** Do not tag or distribute 172.51 as final until these unresolved requirements and tests pass. A green GitHub CI verifies code/asset correctness, not runtime gameplay or feature-completeness.
