# Multichemistry construction — WIP, not a playable build

Base: generator 133.2 source on build-133.1-generator-visuals. This branch must not be released or compiled as a finished update until the acceptance checklist is complete.

## Reference provenance
Existing CSB, Saft SBM84, Samsung INR21700-50E and EVE LF280K references remain intact (see battery-core.md). Samsung is generic Li-ion, not verified NMC. Separate NMC reference: NGE NMC5, 5.45 Ah, 3.66 V, prismatic 120.6 x 12.6 x 69.1 mm, nominal energy density 105 Wh/kg, published 4000 cycles at 80% SOH: https://www.nge-tech.cn/products/cell/prismatic-nmc-cell
Toshiba SCiB 23 Ah, 2.3 V, 116 x 22 x 106 mm, approximately 550 g: https://www.global.toshiba/ww/products-solutions/battery/scib/product-next/product/cell/high-energy.html
Panasonic eneloop AA, minimum 1.9 Ah, 1.2 V, 14.5 x 50.5 mm, 27 g: https://www.panasonic.com/global/energy/products/eneloop/br/lineup/eneloop.html
HiNa NaCR32140-MP10, 10 Ah and 3 V, manufacturer product announcement: https://www.hinabattery.com/en/index.php?id=77 ; catalogue https://www.nacells.com/en/catalog/oc-product-hina-official-cell-1 . Sodium dimensions and mass are provisional catalogue estimates.
Certification example for a separate Molicel P42A reference: https://www.molicel.com/wp-content/uploads/2202-IECA1-INR21700P42A-001-Cert.pdf (IEC 62133-2:2017+A1:2021). It does not certify any IED model or the NGE cell.
Industrial lithium safety requirements: https://webstore.iec.ch/en/publication/64073 (IEC 62619:2022).
Portable nickel systems: https://webstore.iec.ch/en/publication/82493 (IEC 62133-1:2026).
All OCV tables, effective DC impedance, thermal parameters, charge envelopes, cycle/aging and abuse parameters of the new profiles are preliminary simulation estimates unless explicitly tied to published conditions. No claims of certification, safe physical pack design, or validated predictive failure thresholds. The NiCd physical envelope is provisional and needs primary-source confirmation.

## Present in this commit
- Distinct experimental chemistry profiles; no changes to original lead parameters.
- Six existing enclosure dimensions reused solely as geometry; sealed-cell formats, S/P, clearance, layout moves, copper losses, mass and volume validation.
- Independent state per series group, symmetric parallel members, conserved energy accounting; a bare pack has no implicit BMS. Protection policy is a direction-specific decision, not yet connected to a switch.
- JUnit coverage for packing, copper, group mismatch, energy accounting and protection; not yet executed.

## Release gates (unchecked means incomplete)
- [ ] Primary datasheet curves digitized, charge and aging calibrated by chemistry; verify exact cell dimensions and provenance.
- [ ] Actual Forge block registration for all case sizes and chemistries; geometry, collision, terminal positions, rotations, open/sealed models, textures and inventory icons.
- [ ] Dedicated build studio, inspect view, material deposition, layout editor, save draft, complete telemetry and cell/group inspection.
- [ ] Per-chemistry material logistics; no fake creation of energy when assembled; cells and other materials consumed atomically.
- [ ] NBT schema with group states, validated reload, break/place behavior and authoritative native solver adapter.
- [ ] Optional BMS with independently measured group voltage, directional isolation, latching, reset and dissipative balance; thermal coupling and appropriate per-chemistry failure and charging mechanisms.
- [ ] Dedicated CC/CV and nickel charge termination; finite input/output energy, configurable ratings.
- [ ] Climate sampled into persistent thermal state; no chunk-force-loading regressions.
- [ ] Lightning and protection system is a separate unfinished feature; no release claim.
- [ ] Full automated regression suite and Forge/in-game acceptance; no build before implementation complete.

## Second WIP commit
Added strict group-state NBT, materials calculations, an unregistered native floating MNA adapter, and tests for round-trip and material authorization. The adapter is not yet connected to block registration, inventory or UI. Do not confuse the isolated model with a playable battery. No tests or build executed.

## Third WIP commit
Added 42 new enclosure registrations (seven chemistry families, six sizes), a first native studio with five views, material item/catalog wiring and per-chemistry exterior model variants through existing geometry generation. New cells are manufactured gameplay components, not editable flooded electrodes. Material item icons are placeholders. The 3D appearance, screen usability, break/place projection, material transaction and all native integration remain uncompiled and unvalidated. Charger and BMS actuation, chemistry calibration, thermal coupling and lightning remain release gates.

## Fourth WIP commit
Reduced enum initializer size by reusing immutable collision envelopes, corrected creative-catalog regression fixture and item color generation. Added a first optional, inventory-funded BMS with latched next-step contactor trip and energy-accounted passive balancing. Added resident biome/rain temperature sampling (retains last sample when unloaded) and preliminary chemistry-dependent calendar and thermal effects. BMS is bidirectional isolation with manual reset, not directional FET actuation, and must be validated in-game. New battery charging equipment and lightning are not yet implemented. No compilation, tests or release.

## Fifth WIP commit
Added separate four-terminal multichemistry bench and industrial charger candidates, a common charge controller with lithium/sodium CC/CV termination and preliminary nickel constant-current delta-V/charge/time termination (no automatic float), finite input/output energy buffers and complete electrical telemetry. The nickel profile cannot infer battery temperature from the two output wires; this is not a real-world charger design. Tests are authored but not executed. Charging calibration, complete visual acceptance, native smoke tests, thermal coupling and lightning remain unfinished. No compilation or release.

## Sixth WIP commit: verified reference anchors and group heat exchange

Reviewed the following manufacturer specifications (some hosted by third parties):
- Samsung INR21700-50E, tentative v0.2, pp.2–5: https://files.batteryjunction.com/frontend/files/samsung/datasheet/SAMSUNG-50E-21700-Datasheet.pdf . Existing 4.9 Ah minimum, 3.6 V, 2.45 A standard charge, 4.9 A maximum charge, 9.8 A continuous discharge and 2.5 V cutoff agree. Drawing height 70.8 mm; use conservative sleeved clearance diameter 21.6 mm. AC impedance is not interchangeable with DC resistance.
- Saft SBM range, 2024 catalogue p.14: https://fp-me.com/wp-content/uploads/2024/09/SAFT-SBLE_SBM_SBH_EN_22153-0524-2.pdf . SBM84 width 195 mm, height 411 mm, 2-cell block length 79 mm, mass 4.9 kg per cell; model uses half block length as conservative cell envelope. Vented NiCd is not a sealed nickel battery.
- Panasonic BK-3MCC: https://files.batteryjunction.com/frontend/files/panasonic/datasheet/Panasonic-Eneloop-BK-3MC-Datasheet.pdf . 1.9 Ah minimum, 1.2 V, 14.35 x 50.4 mm, 27 g, 2 A fast charge with a compatible charging system; discharge operating temperature 0–50 C. The updated OCV knots are approximate inferred relaxed values from the 0.4 A loaded curve, not measured OCV. 1.8 V is a provisional nickel charger compliance limit, not a recommended constant-voltage charge setpoint.
- EVE LF280K specification: https://csiag.de/wp-content/uploads/2024/10/LF280K-280Ah-Product-Specification-Version-B-2023.pdf . 6000-cycle result is conditional on test rate, 25 C, compression and retention criterion; not an unconditional pack guarantee.
- Toshiba SCiB 23 Ah: https://www.global.toshiba/ww/products-solutions/battery/scib/product-next/product/cell/high-energy.html . Geometry and nominal ratings confirmed; catalogue short-time power is not a continuous current rating.
- NGE NMC5: https://www.nge-tech.cn/products/cell/prismatic-nmc-cell . Manufacturer lists 10C continuous charge/discharge; corrected max-charge reference, other DC/OCV/aging parameters remain preliminary.
- HiNa sodium: https://www.nacells.com/en/catalog/oc-product-hina-official-cell-1 . 10 Ah, 3 V, nominal 110 Wh/kg; cycle figure uses different conditions and must not be treated as an 80% SOH calibration.

Safety standard scopes verified: IEC 62619:2022 industrial lithium (https://webstore.iec.ch/en/publication/64073), IEC 62133-2:2017+A1:2021 portable sealed lithium (https://webstore.iec.ch/en/publication/70017), IEC 62133-1:2026 portable sealed nickel (https://webstore.iec.ch/en/publication/82493). Panasonic IEC 61951-2 cycle-count comparison: https://www.panasonic.com/global/energy/products/eneloop/en/lineup.html . These are reference standards, not certification of the mod or all referenced products. The standards differ in scope. No claimed certification.

Added geometry-based group heat exchange with exact pairwise exponential updates, bounded work proportional to occupied slots, and supplemental busbar/balance heat without double-counting the electrical ledger. Individual parallel members remain symmetric; contact conductance and cooling are estimates. Added group OCV, resistance, capacity, chemical energy and approximate terminal-voltage telemetry. Added unexecuted conservation tests. No build or CI requested.

## Seventh WIP commit: studio visualization and asset review
- Replaced all seven placeholder vanilla item icons with individual 3D manufactured-cell models (stepped cylindrical or prismatic construction, terminals, label panel, vent where appropriate); added actual component models for BMS, insulation and support stock.
- Added an OCV/predicted steady-load curve view to the battery studio, fixed missing-measurement display and improved layout lookup performance. Model curves are not claimed to be measured.
- Added smoke projection for overheated manufactured-cell packs. Cosmetic only, no extra energy or damage.
- Bound multichemistry charger output by its equipment power rating and added a provisional nickel compliance termination fallback.
- No client render, compilation or tests executed. Exterior case assets still need in-game visual acceptance. Lightning still pending.

## Eighth WIP commit: first atmospheric disturbance integration
Added a server-side storm lightning queue, selecting exposed resident terminal/cable samples and attaching a one-tick finite-energy electrical source to the existing persistent network island. Grounded networks use their actual earth-return path; floating networks may receive only differential nearby coupling between distinct terminals. No permanent synthetic ground bond. The source has a passive internal energy ledger and uses at least 128 solver substeps in an affected island. Cable heating uses the integrated square-current window for these transient ticks rather than the last current sample. Existing arrester, protection, arc and device models receive the actual solved values, including detached equipment in the island. It is a millisecond-scaled game approximation, not a real lightning waveform or electromagnetic traveling-wave solver. Cable sampling approximates injection at a terminal, not the precise strike point; visual-only storm lightning filtering, isolated/indirect coupling, surge-device response and actual in-game damage remain unverified. No new shield wire or interception system yet. Authored energy/solver tests; not compiled or executed.

## Ninth WIP commit: reference evidence and charge-rating review
- EVE LF280K: third-party-hosted CB test certificate JPTUV-120529, TÜV Rheinland Japan, 2021-04-01, IEC 62619:2017, report CN21LSPD 001, explicit LF280K 3.2 V / 280 Ah cell: https://www.nkon.nl/ua/amfile/file/download/file/1640/product/5926/ . Certificate copy reviewed visually; current status not independently verified in IECEE database. It does not certify an IED pack or any other EVE model.
- Toshiba SCiB module catalogue: https://www.global.toshiba/ww/products-solutions/battery/scib/product-next/product/module/2p12s.html . Certain 23Ah-cell module models list IEC 62619, UL 1973 recognition, cell monitoring, and balancing. This is module-level evidence, not a stand-alone certificate for all SCiB cells.
- HiNa 2023 manufacturer test report: https://www.perma-batteries.com/wp-content/uploads/2023/12/Hina-NaCR32140-MP10-Test-Data-202310.pdf . 10 Ah at 25 C, 3.95–2.0 V, rated 3 V, diameter 33.2±0.2 mm, height 140±0.3 mm, 270±5 g, DC impedance ≤10 mOhm measured on specified pulse. Separate distributor sheet: https://www.master-instruments.com.au/file/67581/1/HiNa%20Battery-NACR32140-MP10.pdf . 30 A continuous, 5 A standard, conditional charge-temperature limits and 3000-cycle retention criterion of 70%. Corrected nominal model cutoff, dimensions, charge rating and mass; 2000 cycles to 80% is an explicit game estimate, not a datasheet result. No extrapolation of a real safety certification. OCV knots remain provisional.
- EVE LF280K 2023 version B mechanical tolerances now respected by packing geometry. Existing reference mass and temperature limits are retained as conservative model parameters.
- Studio exposes evidence and certificate scope separately; no claim that IED equipment is certified. Charger configuration now enforces output power as well as voltage/current. BMS trip text reports the actual affected direction.
- No compilation, tests or release. Remaining work: detailed OCV/RC calibration, client/world validation, dedicated interception/shield components, and transient tests with protection.

## Tenth WIP commit: interception and earth-path validation
Added a conservative metallic-continuity graph for lightning interception using intact native cable links, passive metallic devices, mesh contacts and verified ground electrodes; scheduling-island membership alone is not proof of a shield's earth continuity. Existing bare cables may serve as overhead shield wires if they have a verified metallic route to earth and pass the game geometry interception heuristic. A vanilla upright lightning rod with an actual IED terminal immediately below routes a strike into the network rather than suppressing it. The source still solves against the actual finite ground, clamps and connected equipment. No universal immunity or engineering-certified protection radius is claimed. Dedicated rod/cable item variants not added; reuses existing assets. Test sources added for continuity, open paths and device exclusion. Not compiled or executed.

## Eleventh WIP commit: external observations and surge heating
- Fixed native device observations for both new charger ratings and all cell packs, including explicit live/checkpoint telemetry mappings. Checkpoint observations deliberately omit unavailable terminal measurements.
- Earth continuity now uses one cached multi-source shortest-path computation per event, instead of repeating a traversal for every shield-wire sample.
- Direct strike selection includes intact insulated cables; ordinary shock/arc contact rules stay unchanged. Injection remains approximated at a connected cable endpoint, not a midspan traveling wave.
- Added an integrated square-current surge thermal path, with immediate conductor failure when the estimated temperature crosses the material melting point; ordinary heat timer and overheating configuration retained. No synthetic damage applied in parallel with the actual solved current.
- Added cable surge tests, not executed. No compilation or release. New API observations, protection behavior, candidate selection, assets, chemistry calibration and all acceptance tests still require validation.

## Twelfth WIP commit: enclosure model detailing and native integration fixtures
Rebuilt the visual additions for all 42 new enclosure variants so the accents are actually in front of the original front panel; differentiated cylindrical racks, NMC service panels, LFP module doors, LTO cooling fins, NiCd vent bands, NiMH cassette panels and sodium-ion monitoring strips. Added open-only internal support rails, preserving empty carcases, original terminals and inherited collision envelope. No fake cells shown in an unassembled shell. Existing lead geometry unchanged. Added native construction identity, discharge, charger and checkpoint regression fixtures. These are authored tests, not passing test results. No build or client render performed.

## Thirteenth WIP commit: final-model review, performance curves and dimensional corrections
Reviewed Samsung SDI INR21700-50E specification v0.2 p.6 (https://files.batteryjunction.com/frontend/files/samsung/datasheet/SAMSUNG-50E-21700-Datasheet.pdf), including 0.2C/1C/2C capacity comparison and low-temperature test, and EVE LF280K version B p.1–3 and Appendix V (https://man.arcotec.de/70300-eve-lf280k-lifepo4-battery-en.pdf). EVE's graph is a loaded constant-power energy curve, not a relaxed OCV measurement. Corrected LFP maximum mechanical dimensions and short-duration reference pulse capability for constructed packs only. Samsung charge-termination fraction follows its standard-charge 0.02C reference subject to the selected current limit. Added chemistry-specific resistance response for newly constructed packs only; no change to old lead or reference-pack resistance. The accessible-capacity estimate derives from the cutoff crossing of the modeled loaded curve at fixed temperature and is separate from chemical SOC. These coefficients are estimated, not a numerical fit validated against all manufacturer data. Improved equivalent busbar losses with square-current weighting while keeping actual copper mass. Added defensive geometry/NBT validation and strike UUID deduplication. Authored tests remain unexecuted.

## Fourteenth WIP commit: fitted Samsung cutoff anchors and protection regressions
Introduced a distinct constructed Samsung 21700 approximate OCV knee and effective DC resistance fit against the published 23 °C rate-capacity and -10 °C cutoff-capacity figures. The existing reference battery fixture remains unchanged. This is a fixed-temperature equivalent-circuit fit to sparse capacity anchors, not a digitized full OCV or independently validated dynamic response. Removed per-call coefficient-array allocation from the pack resistance calculation. Added native graph regression fixtures for differential/grounded transient sources, finite earth paths, clamp energy and persistent load losses. No test result is claimed before execution.
