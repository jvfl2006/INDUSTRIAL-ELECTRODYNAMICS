# Roadmap

No release dates are promised. Prioritize physical correctness, reproducibility, performance and useful educational feedback.

## Current milestone — closed alpha

Freeze a reproducible build, verify installation, collect independent DC/AC, transformer, three-phase, battery, converter and cable results. Triage crashes, numerical conservation errors and world persistence before cosmetic work.

## Current engineering priority — long-distance grid

See [long-distance grid design and acceptance gates](LONG_DISTANCE_GRID.md). Client cable visibility is the first isolated change; persistent component/thermal/protection simulation and optional Distant Horizons integration remain implementation milestones.

## Next development priorities

- Audit solver measurements, sampling, numerical stability and energy budgets including stored-energy changes.
- Expand converter/charger displays: input/output power, efficiency, losses, accumulated energy and explanatory formulas.
- Improve cable inspection and diagnostics; resolve stale creative battery commissioning state if reproduced.
- Design dedicated portable multimeters with realistic range progression, advanced measurement functions and no routine durability/battery maintenance; preserve the usefulness of CTs/VTs and oscilloscopes.
- Improve educational tooltips and test-world examples.
- Validate larger equipment, protections and world lifecycle before public distribution.

## Longer term

Electrical machines and controls, further instrument families, independently validated industrial networks, deeper upstream integration and FE interoperability where verified. Immersive Engineering is a planned integration target; HBM is outside the initial scope. Public release, project licensing and redistribution policy require a maintainer decision.

[Previous revision](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/blob/d1fb5e5e6e072385dcb543492b18c867601e7830/docs/ROADMAP.md) preserves earlier milestones.
