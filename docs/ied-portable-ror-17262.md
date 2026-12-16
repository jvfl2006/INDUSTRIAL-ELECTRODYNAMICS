# IED 172.62 - Portable native HBM Redstone over Radio remote

## Operation
- Item ID: `industrialelectrodynamics:portable_radio_remote` in Automation creative tab.
- Right-click in air: toggle frequency between 0 OFF and 15 ON.
- Shift + right-click: edit frequency, save, explicitly send ON or OFF.
- Native HBM Modernized 0.3.0-beta.2 `RTTYNetwork.broadcast(Level,String,Object)` invoked at runtime; no HBM classes shipped in IED, and starting IED without HBM remains supported.
- On same dimension, all HBM original Receiver torches with the exact same channel accept the 0-15 numeric signal, using their own vanilla redstone output. HBM torch block itself allows mounting on any of the six faces supported by its base shape.
- State survives save/reload per dimension via `SavedData` and is sent each server tick on configured frequencies. No scanning nearby blocks and no chunk tickets.
- Up to 256 channels per dimension; channels are case-sensitive and limited to safe ASCII characters. Server validates held remote, frequency and actions and applies cooldown.

## Important chunk limitation
Vanilla/HBM redstone in unloaded chunks **does not run**. This implementation has unbounded radio range and persistent *desired state*, so a receiver recovers current state when its chunk loads; it does **not** switch unloaded physical machinery instantaneously. No silent force-loading is performed. To actuate redstone while nobody is nearby requires an explicit chunk-loading feature with bounded tickets.
The RTTY board is dimension-keyed: transmissions do not cross dimensions. HBM sums simultaneous numeric signals on a channel: do not share a remote channel with other transmitters.

## Manual acceptance
1. With HBM beta.2, place a Receiver on wall, floor, and ceiling; configure all to the same frequency.
2. Hold remote. Set frequency with Shift+right-click. Right-click to toggle 0/15; confirm three receivers emit.
3. Put one receiver far away; check dimension isolation; unload its chunk; change remote; load chunk; check final state.
4. Restart server/world with remote off hand and with remote stored in chest; verify last channel state replay.
5. Retest vanilla redstone emission, existing Leviathan ROR reading/control, all existing machines, and starting without HBM.
6. Avoid conflicting HBM transmitters on the same channel and test in backup world.

## Automated evidence
`PortableRadioRulesTest` tests naming and output range. The GitHub Actions workflow must compile and publish the candidate; **no client gameplay test is implied by compilation**.
