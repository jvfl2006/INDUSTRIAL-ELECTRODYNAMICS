# Component guide — Alpha 7

This is an inventory overview, not certification that every configuration works. The linked development notes specify models and outstanding tests.

| Family | Use / notes |
| --- | --- |
| Sources and meters | Configure DC or AC voltage, frequency and source limits; independent block meters and oscilloscope. Use voltage readings across nodes and series current measurement. |
| Passive components | Resistive loads and reactive components; [resistor family](resistor-family.md), [historical reactive tests](ALPHA-0.2.1.md). |
| Transformers | Compact and modular windings, core and supervisor; [connections](TRANSFORMER-CONNECTIONS-alpha3.md), [construction](TRANSFORMER-CONSTRUCTION-alpha4.md), [revision](TRANSFORMER-REVISION-alpha5.md). |
| Three-phase grid | Source, star/delta boards, transmission lines, breakers; distinguish phase-to-neutral and line-to-line readings. |
| Converters | Rectifier bridges and averaged inverter ports; [conversion](ALPHA6-CONVERTERS.md), [startup](ALPHA6-INVERTER-STARTUP.md), [protection](ALPHA6-INVERTER-PROTECTION.md). |
| Protection | Fuse, thermal-magnetic breaker, RCD, overload, voltage and phase relays; [protection notes](ALPHA6-PROTECTION.md). |
| Infrastructure | Single-pole connectors, cables, instrument transformers, busbars, voltage-class equipment, towers and earth; [cables](ied-cables-alpha.md), [connectors](ied-connectors-and-insulation.md), [voltage classes](substation-voltage-classes.md). |
| Battery | Six lead-acid case sizes, identical-compartment equivalent, series/parallel layout and construction stock; [design](lead-acid-design.md), [core](battery-core.md), [charger](lead-charger.md). |
| Tesla / high voltage | Modular coil, RF energy accounting and game-scale discharge effects; [Tesla overview](ALPHA7-TESLA.md), [high-voltage engine](ALPHA7-HIGH-VOLTAGE-ENGINE.md), [electrical audit](electrical-audit-patch.md). |

The [creative catalog](creative-inventory-catalog.md) records an earlier inventory snapshot; the live creative inventory is authoritative. Some rotating-machine parts are construction modules, not proof of a validated complete motor or generator.

The portable **DM-300 Industrial True RMS** is included in build 123.1. It has a rotary selector, contextual subfunction panel, clamp and probe measurements, live LCD/HUD, visible test leads and an in-game guide. Its supported modes include DC/AC voltage and current, passive component tests, frequency, power, energy, fundamental phase and harmonic analysis subject to solver resolution. NCV, inrush and simultaneous three-phase analysis remain unavailable. Additional instrument tiers and energy/efficiency diagnostics remain roadmap items.
