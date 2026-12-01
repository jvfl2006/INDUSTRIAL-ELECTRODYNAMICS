# Alpha.6 protection equipment

Gameplay models, not certified real-world equipment or personnel safety calculations.

- Existing single-pole cartridge fuse: irreversible melting, heat memory. Existing HV switches and linked pilot relays are preserved.
- Two-pole thermal-magnetic breaker: current squared / exponential cooling, peak magnetic release at 8 × nominal RMS equivalent for sinusoidal current. Both contacts open together. Thermal overload needs cooling before reset.
- Two- and four-pole differential breakers: signed sum of all series conductor currents, measured synchronously, true RMS of residual including DC in this game model. The neutral or second return conductor is switched as well. Connect every active conductor through the same device, and leave PE outside. Default .03 A residual and .2 s game delay. No individual overload protection in these DRs.
- Voltage relay: two series contacts, upstream RMS, fixed 80% under / 115% over nominal band, adjustable delay. No automatic reclosing.
- Thermal overload relay: three series contacts, independent per-phase thermal memory with longer time constant. No short-circuit rating; use upstream protection.
- Phase monitor: four series contacts with explicit neutral, upstream severe phase loss, sequence, line-voltage unbalance and voltage limits. Configurable expected ABC/ACB and delay. Neutral must be connected for phase-to-neutral measurement. Unknown/distorted phase sequence is not classified as valid reverse sequence.
- DPS: two-terminal bidirectional passive shunt, finite slope above 400 V instantaneous, energy capacity 2000 J. Connect in parallel across protected conductors. Wear is persistent; opens to finite leakage when exhausted. No automatic replacement or reset.
- All new contact devices use finite on/off resistance, no separate arc model in this revision. Very high impedance input-only sensing links ensure one solver network; no bypass of open contacts. Separate per-device models, animated mechanically ganged handles, visible trip flag, configuration and diagnostic panels. Creative inventory registration (same lab progression as existing equipment).
- Manual rearm leaves contacts open. Trip cause and thermal/surge state persist in block entity NBT. Existing HV breakers/phase breaker left unchanged.
- Validate actual wire alignment, opening under inductive load, chunk save/load, surge coordination, and real game visual state. Full system grounding upgrade remains separate.

- The DR panel TEST button enables a finite bypass resistor from upstream phase to downstream return for a bounded interval, rather than forcing a trip flag. It requires a closed powered circuit and does not guarantee a trip at inadequate voltage. The solver circuit test exercises an actual external return bypass.
