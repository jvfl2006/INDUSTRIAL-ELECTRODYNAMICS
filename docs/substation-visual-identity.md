# Substation visual identity — build 100 target
Baseline: 3c04500d538828df4fc0048dd47f8d5740ab0295 (build 99). 40 independent material palettes and texture sets; world and inventory share one geometry/material source. New generated inventory models for all classes. Other families and the original Ateliê palette untouched.

Design: 36 kV compact dark molded insulation, 145 kV classic porcelain, 245 kV alternating sheds and collars, 550 kV segmented sheds and grading-ring details. Family-specific housing and insulation colors; front rating plates where space permits, tank ribs, frame trim. Rings/collars are visual geometry, not added electrical branches. Existing blade hinge locations, animation and dimensions retained. Dedicated copper finish on animated blades.

| ID | Class | Sheds reviewed | Old boxes | New boxes |
|---|---:|---:|---:|---:|
| hv_bushing | 245 | 20 | 25 | 32 |
| ehv_bushing | 550 | 39 | 44 | 65 |
| hv_post_insulator | 145 | 6 | 13 | 13 |
| ehv_post_insulator | 550 | 31 | 36 | 52 |
| hv_suspension | 245 | 27 | 32 | 37 |
| hv_anchor | 245 | 20 | 26 | 27 |
| ehv_anchor | 550 | 44 | 50 | 64 |
| hv_breaker | 145 | 30 | 50 | 55 |
| ehv_breaker | 550 | 62 | 90 | 133 |
| hv_disconnector | 145 | 16 | 29 | 30 |
| ehv_disconnector | 550 | 24 | 35 | 60 |
| hv_earth_switch | 145 | 16 | 29 | 30 |
| hv_arrester | 145 | 12 | 19 | 19 |
| hv_current_transformer | 145 | 11 | 22 | 25 |
| hv_voltage_transformer | 145 | 24 | 43 | 48 |
| mv_breaker | 36 | 10 | 25 | 28 |
| hv245_breaker | 245 | 42 | 63 | 84 |
| mv_disconnector | 36 | 14 | 25 | 26 |
| hv245_disconnector | 245 | 22 | 33 | 48 |
| mv_earth_switch | 36 | 14 | 25 | 26 |
| hv245_earth_switch | 245 | 22 | 33 | 48 |
| ehv_earth_switch | 550 | 24 | 35 | 60 |
| mv_current_transformer | 36 | 3 | 13 | 16 |
| hv245_current_transformer | 245 | 19 | 29 | 47 |
| ehv_current_transformer | 550 | 38 | 48 | 80 |
| mv_voltage_transformer | 36 | 10 | 27 | 30 |
| hv245_voltage_transformer | 245 | 40 | 65 | 86 |
| ehv_voltage_transformer | 550 | 78 | 107 | 154 |
| mv_arrester | 36 | 6 | 12 | 12 |
| hv245_arrester | 245 | 25 | 31 | 37 |
| ehv_arrester | 550 | 44 | 50 | 69 |
| mv_bushing | 36 | 6 | 11 | 11 |
| hv145_bushing | 145 | 11 | 16 | 16 |
| mv_post_insulator | 36 | 3 | 8 | 8 |
| hv245_post_insulator | 245 | 17 | 22 | 28 |
| mv_suspension | 36 | 2 | 9 | 9 |
| hv145_suspension | 145 | 6 | 17 | 17 |
| ehv_suspension | 550 | 26 | 57 | 69 |
| mv_anchor | 36 | 6 | 11 | 12 |
| hv145_anchor | 145 | 11 | 17 | 17 |

Static checks: dimensions, terminal coordinates, air-switch metadata unchanged; original port cuboids preserved; all modified geometry within its bounds. Java collision boxes regenerated from same JSON coordinates. Packaged asset verifier checks all 40 unique texture fingerprints, matching inventory/world references, and file presence. Visual review and Forge build still required.
