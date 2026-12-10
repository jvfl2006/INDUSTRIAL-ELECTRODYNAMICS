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
