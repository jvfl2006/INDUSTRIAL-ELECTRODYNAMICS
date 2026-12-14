# IED 172.55 | Native HBM Modernized Redstone over Radio compatibility

**Status:** Experimental candidate, not an in-game certified release.

## Source of truth
Verified directly against the user's original `hbm_m-0.3.0-beta.2+1.20.1-forge(6).jar` using `javap`, and official HBM release v0.3.0-beta.2 source:
- `com.hbm_m.api.redstoneoverradio.IRORInfo#getFunctionInfo()`
- `IRORValueProvider#provideRORValue(String)`
- `IRORInteractive#runRORFunction(String,String[])`
- `RadioTorchReaderBlockEntity`: reads `VAL:<metric>`, up to 8 names/channels per torch; the HBM itself broadcasts.
- `RadioTorchControllerBlockEntity`: receives `FUN:<function>` from a HBM channel; the HBM itself performs listening.
- `RadioTorchSenderBlockEntity` and `RadioTorchReceiverBlockEntity` operate on vanilla Redstone; IED does not replace them.
- Original RBMK Gauge/Graph/Numitron/Indicator and consoles are unmodified and reused.

## Technical implementation

1. Two optional Mixins make native `IedBaseBlockEntity` and Leviathan generated proxy blocks implement the **real HBM interfaces**, not a parallel protocol. Each Mixin is skipped if the HBM classes are not present.
2. HBM interface compile stubs live in the `hbmApiStubs` Gradle source set, `compileOnly`; no HBM class or binary may be packaged in the IED JAR. The published HBM beta.2 JAR is the authority at runtime.
3. Telemetry: server-thread-owned, cached per device/tick, physically real process measurements from the durable native solver, Forge Energy/fluid capability readings or the live Leviathan supervisor. Numeric values not measured or suspended are omitted, not set to fake zero. No chunk loading or simulated pipe transfers.
4. Attaching a Reader to any valid IED block entity works directly; for Leviathan, any original part or generated proxy delegates to its supervisor. There is no extra IED radio transmitter block, no IED radio channel, no new monitor block.
5. HBM Controller access is **opt-in per machine** and disabled by default: an OP2 user explicitly enables it. Because radio channels identify no sending user, anyone able to transmit on a configured channel can then submit allowed functions.
6. Allowed commands are finite, case-insensitive and reject extra parameters. Leviathan: `trip`, `stop`, `brake_on`, `brake_off`, `vent_inlet`, `vent_exhaust`. Native programmable sources: `enable`, `disable`. Native switching grid devices: `open`, `close`. Other machines are read-only. Existing native physics and interlocks remain authoritative.
7. Nothing in the existing ICS monitors, original HBM devices, world saves or equipment registries is deleted. The old IED-ICS is neither extended nor required by HBM radio.

## How to test in Minecraft

1. Install IED 172.55, the official HBM 0.3.0-beta.2 separately and the existing required mods. Backup the world.
2. Use `/ied ror inspect <x> <y> <z>` to list actual `VAL:` readings and possible `FUN:` operations for an IED entity.
3. Place an **original HBM Radio Torch Reader** on the physical machine block. Configure one of its eight slots, e.g. `rpm` on Leviathan or `sv` on a live transformer, with an arbitrary valid HBM channel. The HBM Reader adds `VAL:` itself.
4. Configure an original HBM graph, gauge or numeric display to the **same channel**. Confirm the displayed value changes when the machine actually changes.
5. For control, use `/ied ror enable <x> <y> <z>` while targeting the actual machine or Leviathan supervisor. Attach the **original HBM Radio Torch Controller**. Configure a separate channel carrying `stop`, `trip`, `open`, `close`, etc. The HBM adds `FUN:` itself. Test native refusal states and unloaded chunks; do not test dangerous radio operations on important worlds.
6. Stop accepting radio control after testing with `/ied ror disable <x> <y> <z>`. Read-only radio telemetry remains available.

### Examples of native telemetry
- Leviathan: `VAL:rpm`, `VAL:power_w`, `VAL:inlet_mb`, `VAL:exhaust_mb`, `VAL:vent_inlet`, `VAL:vent_exhaust`.
- Grid: `VAL:vrms`, `VAL:irms`, `VAL:watts`, `VAL:frequency`, `VAL:tripped`, only when actually measured.
- Transformer: `VAL:pv`, `VAL:pi`, `VAL:sv`, `VAL:si`, subject to each side's measurement-validity flag.
- Generator, batteries, converters, distribution equipment: all real numeric keys published by their currently authoritative native live panel; not guessed names.
- Auxiliary machinery: actual Forge Energy/Fluid capabilities, or native coupled shaft RPM, where supported.

## Security and limitations

- HBM's `selfdestruct` message can destroy HBM radio blocks; do not expose public channels or issue arbitrary commands.
- Every new controller function requires per-machine opt-in. HBM's radio protocol has no sender authentication. The bridge never bypasses a turbine trip, safety interlock, native electrical authority or a world-chunk guard.
- This is **not** an assertion that every IED block has useful native telemetry. Blocks that do not expose a live panel, supported capability or mechanical speed correctly publish no fictitious measurements.
- HBM Receiver/Sender continue to use ordinary Minecraft Redstone. Machines without native Redstone input/output do not acquire a new direct Redstone control port merely because ROR is available.
- Verify real dedicated server with and without HBM, actual HBM Reader and Controller, all eight channels, source/switch/Leviathan, unloaded chunks, old worlds, and production binary. Passing CI alone does not certify these runtime interactions.
