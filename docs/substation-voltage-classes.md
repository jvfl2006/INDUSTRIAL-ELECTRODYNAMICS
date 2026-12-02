# Substation voltage-class expansion

Baseline: 8428ebbba0d089d17b0d9ab1f368fb393fe2a3e4. 40 items across 10 families, 24 new items; original 94 item IDs retained (118 total). Existing 550 kV members rebuilt; 36 kV bushing gains a large layout. Existing 145/245 kV geometries otherwise unchanged except 245 kV bushing and strain insulator to separate the size classes. New construction required, as agreed for alpha. No claim of real-world certification.

| Family | 36 kV | 145 kV | 245 kV | 550 kV |
|---|---|---|---|---|
| Circuit Breaker | `mv_breaker` 2×2×2 | `hv_breaker` 3×5×2 | `hv245_breaker` 4×7×3 | `ehv_breaker` 6×10×4 |
| Disconnector | `mv_disconnector` 2×3×2 | `hv_disconnector` 4×4×2 | `hv245_disconnector` 6×6×3 | `ehv_disconnector` 12×9×3 |
| Earthing Switch | `mv_earth_switch` 2×3×2 | `hv_earth_switch` 3×4×2 | `hv245_earth_switch` 6×6×3 | `ehv_earth_switch` 10×8×3 |
| Current Transformer | `mv_current_transformer` 2×2×2 | `hv_current_transformer` 2×4×2 | `hv245_current_transformer` 3×6×3 | `ehv_current_transformer` 4×10×4 |
| Voltage Transformer | `mv_voltage_transformer` 2×2×2 | `hv_voltage_transformer` 2×4×2 | `hv245_voltage_transformer` 4×6×3 | `ehv_voltage_transformer` 5×10×4 |
| Surge Arrester | `mv_arrester` 1×2×1 | `hv_arrester` 1×3×1 | `hv245_arrester` 2×6×2 | `ehv_arrester` 3×10×3 |
| Bushing | `mv_bushing` 1×2×1 | `hv145_bushing` 1×3×1 | `hv_bushing` 2×5×2 | `ehv_bushing` 3×9×3 |
| Post Insulator | `mv_post_insulator` 1×1×1 | `hv_post_insulator` 1×2×1 | `hv245_post_insulator` 2×4×2 | `ehv_post_insulator` 2×7×2 |
| Suspension Insulator | `mv_suspension` 1×1×1 | `hv145_suspension` 1×2×1 | `hv_suspension` 1×3×1 | `ehv_suspension` 2×7×2 |
| Strain Insulator | `mv_anchor` 2×1×1 | `hv145_anchor` 3×1×1 | `hv_anchor` 5×2×2 | `ehv_anchor` 10×3×3 |

## Review
- Existing GridKind resistance/current/voltage/terminal counts kept; family aliases generalize the old CT/PT branches, breaker protection, insulation/corona and arrester shunt. Existing CT/PT ratio and burden remain unchanged. Arrester knee and energy envelope vary with class; 145 kV original unchanged. Switch thermal capacities preserve earlier values; new variants have explicit game-scaled capacities. Existing EHV thermal model otherwise retained. Physical switch gap uses actual port separation and shared arc solver.
- Existing screen structure retained; CT/PT/arrester dispatch widened to the family IDs. No changes to unrelated components or cables. Existing material palette used for new geometry, repeated ribs rather than scaling bitmap textures. New inventory silhouettes generated. Existing EHV icons retained. All creative families contiguous and ascending by voltage; original 94 IDs preserved.
- Section bound raised to 324 cells, one electrical master; reserved empty cells are still part of placement envelope. No old-world migration. State properties use four capacity tiers (15/63/111/323) to avoid giving every small section the maximum number of blockstates. Render bounds use the opposite corner in constant time. Large model count still needs in-game memory and placement performance verification.
- Static generation checks: all added ports inside bounds and represented in geometry, air switch blade tip remains in envelope, catalog unique and complete. Added JUnit matrix and regression assertions; full Forge build and world tests are required before approval.

Second review: exact Java/JSON geometry equality checked for every layout; packaged asset verifier added to CI, including texture references and every section model. Existing item icons retained; new disconnector inventory silhouettes include closed blades. Single-cell models do not register internal section blocks. No simulation test or Forge compilation is claimed until CI reports success.
