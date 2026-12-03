# Battery Core — alpha 7 development / target build 103

## Reference packs and provenance

| Chemistry / reference | Configuration | Rated Ah | Nominal V | Reference charge | Discharge cutoff |
|---|---|---:|---:|---|---:|
| CSB GPL121000 AGM | 6S1P | 100 (20 h) | 12 | max 30 A; 13.5–13.8 V float, 14.4–15 V equalization | 10.5 V |
| Saft SBM 84 | 10S1P | 84 (5 h) | 12 | 16.8 A reference (0.2C), model charge ceiling 42 A | 10 V |
| Samsung INR21700-50E | 3S30P | 147 | 10.8 | standard 73.5 A, max 147 A, 12.6 V | 7.5 V |
| EVE LF280K | 4S1P | 280 | 12.8 | standard 140 A, max 280 A, 14.6 V | 10 V |

Sources:
- CSB RA240531: https://csb-battery.com/wp-content/uploads/2024/07/CSB-Datasheet-GPL121000-%E2%80%93-053124.pdf
- Saft SBM84 performance declaration (84 Ah, 1.02 mOhm/cell): https://saft4u.saft.com/fr/download_file/b0462813-0e93-4ef3-8341-6e64a2fa8d45/English
- Saft block range: https://saft4u.saft.com/en/download_file/e4bc34a2-2d81-4935-869f-a2dc0a6be9a7/English
- Saft technical manual, SOC and temperature effects: https://manualzz.com/doc/64404233/saft-sbh--sbm-technical-manual
- Samsung SDI INR21700-50E v0.2 tentative datasheet: https://manuals.plus/m/e0026871b5cf2a98fd957d48a7c3b498721d179c6fd4c802deada1d4c706fa85
- EVE LF280K: https://www.evebatteryusa.com/_files/ugd/abe55e_7ba2e98dd2884f8d978b861be2b471e2.pdf

CSB nominal 3.2 mOhm, 800 A maximum discharge (not a continuous rating), 2606 A short circuit, 33.5 kg. Saft measured 1.02 mOhm per cell, 10.2 mOhm for ten cells; older manual gives approximately +20% resistance at 50% DOD, +80% at 90% DOD, +40% at 0 C. Samsung 35 mOhm AC impedance upper limit is not DC resistance; 90 cells at 69 g max, continuous 294 A, noncontinuous 441 A, 500 cycle reference. Exact cathode composition not identified; named LI_ION, not a verified NMC formulation. EVE AC impedance <=0.25 mOhm/cell at 1 kHz is not DC resistance; 4 x 5.42 kg; 6000 cycles at 25 C and 2500 at 45 C, under specified compression and 0.5C cycling.

## Explicit model estimates, not manufacturer measurements

OCV tables approximate rested behavior; 0–1% is a modeled exhausted-voltage collapse, not a measured OCV curve. R1, tau, thermal capacities, cooling, abuse kinetics, charge efficiencies, most self-discharge and calendar/cycle factors are provisional. Lithium R0 values are DC model estimates, not converted AC measurements. NiCd charging/temperature envelope, lead and NiCd continuous and cycle ratings are design estimates. Lead 100 Ah is the nameplate C20 rating, not a measured true total chemical capacity. LFP cycle temperature factor matches the two reference test points; the same factor is provisional for other chemistries. Rated capacity and exact integral of OCV intentionally differ from nameplate Wh. No claim of validated Peukert behavior: the CSB 10.5 V discharge table (5.19 A/20h, 71.1 A/1h, 120 A/30min) is a future fit target; one RC alone does not fully describe diffusion or rate-dependent capacity recovery.

## Numerical model

Positive I = discharge. V = OCV - I R0 - Vp. RC solved analytically for constant I per solver step; the stamped voltage uses the interval-average polarization, and the state uses the endpoint. Small conservative slope resistance bounds the frozen-OCV approximation, including when charge reaches zero or saturation. Chemical energy is Qmax times the exact integral of the OCV curve, not nominal V times Ah. All terminal work is signed and the difference between terminal work and stored chemical/RC energy is accumulated as irreversible heat. Heat due to modeled aging is a simplifying assumption. No energy is added by clamping charge at either endpoint. No BMS, rated-current cutoff, artificial source grounding, or automatic charge control. Failure latch is a near-open branch; residual chemical energy stays inaccessible electrically. A provisional lithium exothermic reaction drains chemical energy into heat above a modeled onset (20 C below the failure threshold), including after electrical failure. Its kinetics and onset are not experimentally identified and must not be used as a real safety prediction. Explicit gas, fire, internal shorts, detailed runaway chemistry, cell imbalance, reversible diffusion and detailed calendar aging are future calibration/extensions.

Tests exercise charge, discharge, energy accounting, RC recovery, empty/full boundaries, abuse/failure, profile references and equalization. Full Forge integration still requires game tests.

## Build 105 review

Added deterministic 84,000-step randomized energy-ledger coverage (all four chemistries, seven initial SOCs), long-rest self-discharge and resistance checks, and rejection of inconsistent terminal solutions. RC endpoint update uses expm1 to avoid loss of precision at tiny time steps. The MNA adapter is now decoupled from the Minecraft block entity by a host interface and has direct Power Grid JUnit circuit tests for four loaded chemistries, charging/reversal, parallel equalization and series operation. These solver tests require the Forge/Power Grid dependencies. Experimental commissioning is rejected during an active solve; missing/nonfinite persisted fields fail closed to an empty failed pack. State is marked dirty each game tick. No new production batteries or balance changes were introduced.

## Experimental block

ID: industrialelectrodynamics:battery_core_test, Laboratory tab. The existing laboratory terminal convention is A positive / B negative. The GUI permits creative operators to select chemistry and initialize SOC explicitly (resets the entire test state); ordinary players can inspect only. No survival recipe or loot. State survives save/reload while placed; breaking the test fixture intentionally discards it. Measured current is signed discharge current, and net terminal joules are signed output. Fixed 25 C ambient in this stage. The final family and item-state persistence, detailed effects, climate and charger/BMS are separate work. The adapter stamps one equivalent per pack, no earth reference, and commits only converged solver steps.

## Lead-acid discharge abuse revision

The direct squared overcurrent/pulse damage term is disabled during lead-acid discharge (constructed packs and the AGM reference). Continuous/pulse values remain advisory; charging abuse and other chemistries retain their existing provisional laws. Short-circuit behavior uses the unchanged Norton equivalent, RC polarization, charge depletion and conserved energy/heat accounting. Bulk overheating can still cause latched failure; short-duration local conductor or plate failures are not separately modeled. Regression tests cover short/recovery, multiple busbar areas, solver step sizes, energy balance and actual thermal failure.
