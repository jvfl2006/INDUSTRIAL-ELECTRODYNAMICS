# Substation nightly audit

- Shared game air inception: 500 kV/m dry, 100 kV/m raining, before condition factor. Not engineering design data. AC channel extinguishes on current reversal/zero; DC can sustain if supplied. Re-strike needs inception field. Validate with live solver.
- Effective local thermal capacity: HV disconnector 12 kJ/K, EHV 36 kJ/K, earth switch 8 kJ/K. Provisional game calibration. Existing breaker logic unchanged.
- Grid frequency uses current zero crossings when voltage drop is too small; DC is 0 Hz; idle/undefined displays --. Other samplers unchanged.
- Large CT, PT, suspension, arrester and pilot relay geometry differentiated; CT/PT S1/S2 exposed on back; arrester earth port exposed at base. Preserve block IDs, dimensions and terminal indices; existing cables will move with terminal points. Visual validation required.
- Compact duplicate asset hashes: HV anchor/suspension, EHV bushing/post, HV disconnector/earth switch motion assets, pilot/overcurrent relay motion assets. These legacy/inventory assets are not all redesigned yet. Large bushing and post are same family but different dimensions. Converter section duplicates intentional or need visual check.
- Pending: full equipment-specific panels, nonlinear ZnO arrester and thermal failure, fuse ranges and protection curves, resistors, capacitor families and modular batteries. No new component registrations in this patch.
