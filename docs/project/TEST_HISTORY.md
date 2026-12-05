# Historical test ledger
Historical chat observations, not freshly reproduced or independently certified. Preserve raw logs/screenshots when available.
- Foundation reported 24 V DC/AC RMS 60 Hz, 2 A, 48 W, 2.40 J/tick; PF 0.500 was a separate reported case (verify setup).
- Alpha5 transformer unloaded 200:100: 109.452 V/60 Hz; magnetization 2.230 A, 490.588 VA, 1.268 W, PF .003; linear model. 10 ohm load later showed 640 Hz, 698.318 V, source tripped; suspected numerical instability, later reported fixed. Modular plan TX-01–10: assembly, chunks, ratios, RL/RC, short/DC/overflux, 64/128/256 substeps, save/reload, MSPT, localization/permissions and LAB regressions.
- Cable tests: two bare wires shock, insulated do not; terminals shock; power off stops shock; floating single wire no shock; villager thermal damage after melt. TOP identified cable as PG.
- Disconnect switch: 3 kV AC grounded side produced excessive arc and burn; 30 kV closing explosion; 13.8 kV ~1 m arc questioned; persistent arc/render bug; 30 kV source read 10 kV until 10 kohm series resistor. Thermal fragility noted.
- Fuse 100 A: 24 V AC short source tripped first; 10 ohm series test reported fuse burn; sensitive 110 A source trips first; ~65.5 C, ~4.5 s rupture reported (setup incomplete, do not infer curve).
- Compact transformer: visual mostly approved, one shoe rejected; reported delta V .006 V, I 5.975 A, P .036 W, Hz unresolved threshold.
- Battery build114: charge 14.4 V, 10 ohm resistor, slow SOC; three resistors discharge ~10.7 A, terminal 3.4–3.6 V, SOC .36%, 25 C; OCV 12.28 V at 50%, .25 A discharge separate case; charger DC input 22.9 V/13.3 A, output 14.30 V/20 A, negative output power -110 to -140 W; short failure bug. Setups incomplete, not calibration targets.
- EHV breaker animation approved; HV breaker tripped; arrester interface and terminal issues.
- 129 preview and 130 prototype reported Java tests 2/10/50 km, AC/DC, persistence, break and energy conservation; not equivalent to Minecraft live validation. Prior separate Laboratory build135 reported IED 6/6 and combined 8/8; do not confuse with current branch.
- Historical log: native PG backend UnsatisfiedLinkError no powergridNative7 in java.library.path.
- Consolidation: batch test written for rollback, endpoint lookup, cascade removal; not run. Existing permanent grid tests cover remote residency, NBT round trip, island split/merge, invalid saves. Need CI/build, actual Forge launch, baseline comparison, 2/10/50 km, chunk unload/reload, restart, old-world migration, all device classes, visual and UI tests.

Continuation: tests written (0238b68) for stale view leases, unload retaining cables, explicit destruction, same-position replacement, failed edit preserving checkpoint and dirty flag, index restoration and stale session lease rejection. Not executed. GitHub Actions branch query returned no runs. Verifier allowlist and JAR class check updated (6d8ac23), not executed.
