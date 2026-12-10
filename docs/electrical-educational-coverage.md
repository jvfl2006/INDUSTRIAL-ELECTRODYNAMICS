# Electrical & Educational coverage

Baseline: 281 descriptions, ten creative sections. Actual registry and generated resources must be cross-checked, not inferred from translation counts.

| Requirement | Status | Evidence |
|---|---|---|
| Eight class definitions | IMPLEMENTED | ElectricalClass.java |
| Grid nominal rating centralization | IMPLEMENTED | GridKind.java |
| New equipment variants | PENDING | Full family matrix outstanding |
| Model resources | PENDING | Only ten handbook item models added |
| Interfaces | PENDING | Handbook screen implemented, equipment GUI revision outstanding |
| Supervisor admission | IMPLEMENTED | Legacy peak values retained, common 8-cell/2-group minimum |
| Per-winding insulation and universal supervisor | PENDING | Migration and edit paths not implemented |
| Detailed grid tooltips | IMPLEMENTED | Shared family-specific localized guidance |
| All equipment tooltips | PENDING | Non-grid items retain existing descriptions and handbook reference |
| Handbook collection | IMPLEMENTED | 10 items, 80 sections, 30 exercises per language |
| Full bilingual parity | PENDING | New handbook and guidance strings bilingual; old keys outstanding |
| Validation and final release | PENDING | CI and graphical client required |

## Build 153 grid expansion
72 new distribution, protection and measurement variants across 15 families. See [per-item variant manifest](classified-grid-variants.md). Generated models, textures, blockstates and loot tables use the existing geometry pipeline; actual client validation pending. Other equipment families, full tooltips and insulation coordination remain open.

## Build 154
363 catalog IDs mapped: 353 equipment entries (including shared variants) and ten books. 77 non-grid instructional groups; each item has a distinct summary and applicable purpose, installation, configuration, physics and caution guide. 55 previously missing section names translated from their actual Portuguese masters. Coverage script checks every item and localized guide. Still pending: other equipment UI translation and actual rendering, additional class-specific model/protection integration and final validation.

## Build 155 candidate
| Requirement | Status | Evidence |
|---|---|---|
| Large section cache failure | IMPLEMENTED | dynamicShape on section registry, unchanged layout shapes; graphical smoke rerun required |
| Client preferences | IMPLEMENTED | IedClientSettings and IedSettingsScreen; persistence/locale graphical tests pending |
| Full equipment guide access | IMPLEMENTED | EquipmentGuideScreen with pagination and specifications; actual client acceptance pending |
| Full eight-category settings, server/world authority | PENDING | Not implemented by the client preferences candidate |
| Complete independent localization | PENDING | Resource overlay candidate, legacy literal text, UI refresh and all presentation paths require audit |
| Separate operation explanation | PENDING | Existing authored five guide fields plus summary retained; distinct operation field not yet authored |

## Build 156 candidate
Separate operation section authored for 100 guide groups (all 353 mapped equipment IDs); equal locale-key sets and duplicate detection added to static preflight. Actual-client settings/guide fixture and screenshots added, not yet validated. Content accuracy and all legacy UI strings still require audit.

## Build 157 candidate
Handbook index/navigation and client-only graphics/audio settings implemented. Runtime presentation and full graphical acceptance remain pending. Grid screen translation existence check now uses the active language overlay. This is not a full settings or localization signoff.

## Build 158 candidate
UHV divider uses shared class nominal and peak properties with separate persistent duration-dependent overload state, bilingual diagnostics and targeted regressions. Other equipment coordination remains pending. Actual integration and visual validation not yet confirmed.

## Build 159 candidate
Updated divider integration test to exercise transient survival, persisted partial exposure, sustained failure and persistent isolation; added all-class recovery and cumulative exposure regression. CI pending. Historical entries above remain historical; current full family/GUI/settings/education acceptance remains outstanding.

## Build 160 candidate
Build 159 synthetic divider regressions passed; rated native divider fixture failed at latch/next-solve boundary. Build 160 checks the first following authority tick, clears stale tap readings, adds graphical fixture readiness diagnostics and localized dynamic grid metrics/settings entry. Runtime, visual and restart gates pending. No final release.

## Build 161 candidate
Build 160 native pipeline and same-world restart validated (run 48664782915). Graphical setup failed before client launch (run 48664783036); experimental core geometry moved outside neighboring supervisor discovery spheres with strict placement checks and failure diagnostics. Actual-client gate remains pending. No final release.
