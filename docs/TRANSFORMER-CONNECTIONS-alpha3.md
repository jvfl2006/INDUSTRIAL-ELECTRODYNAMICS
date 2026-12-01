# Transformer connections / 0.4.0-alpha.3
Existing legacy controller and winding IDs remain usable. For independent windings select Magnetic Supervisor and Independent Primary/Secondary Winding, now also in Laboratory.
- Closed single magnetic loop, 8–124 cells, both coil types, maximum 16 coil ports. Supervisor touches one segment and has no power terminal. Physics unchanged.
- Broad copper plates, red dot marker; six axes and four radial rotations. Clicked face sets winding axis. Horizontal axis: pads upward; vertical axis: pads toward player. Existing coils default to rotation 0. Re-place before wiring to change orientation.
- module_bushing and module_busbar IDs now represent passive single-pole, six-direction two-terminal blocks. Busbar formerly decorative had two rails; now one pole per block. Bushing INNER is short end below flange in UP orientation; OUTER is long end above flange. Use Power Grid or IED industrial cable on either end. No invisible connection to tank or core.
- Aligned touching busbar/busbar and busbar/bushing ends autojoin at 50 micro-ohms. No side contact or bushing/bushing autojoin. Internal resistances 0.00015 and 0.0004 ohm.
- Insulation ratings, ampacity, large substation models, shock/arc mechanics and thermal simulation unchanged; module conductors have no new safety simulation.
## Test
1. With programmable source and resistor at lab voltage, test continuity of each bushing and busbar; perpendicular neighbors must remain isolated.
2. Align two bars and a bushing without cable at joints; remove one, confirm open circuit; reload and verify joints.
3. Build 3x3 closed core ring with one independent primary and one independent secondary on opposite straight legs; supervisor touches one segment. Configure 100/100 turns before wiring.
4. At 24 V RMS 60 Hz, connect source to primary pads, voltmeter and then load to secondary. Compare readings and losses; no numeric guarantee before game test.
5. Route all four terminals through their own bushings or busbars. Check cable targeting and rendering in all orientations.
6. Break core, confirm coupling ceases; reload and re-form. Check old legacy controller remains usable.
