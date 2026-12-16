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

## Multi-channel expansion, IED 172.63
- **Right click** now opens an interactive live server-synchronized dashboard rather than toggling a single frequency.
- Each handheld has its own persistent ordered list of up to 32 channel names; existing 172.62 handhelds migrate their old channel automatically. New handhelds start with `ied_remote_1`.
- Click a row name to select it for quick access, click the ON/OFF button to change **that channel only**, click X to remove it from the handheld, or add a frequency via the input. Scroll to see more than six channels.
- **Sneak + right click** toggles the selected channel immediately while holding the item. No other channel changes.
- Frequency state still comes from the server-wide, per-dimension RTTY ledger. Multiple handhelds with an identical frequency share its state. The panel refreshes server status every 40 ticks to reflect other players/handhelds. The control reports HBM present/missing.
- Removing a frequency from the handheld does **not** switch it off. That prevents accidentally breaking automation that may be controlled by another remote. To stop it, turn OFF first, then remove.
- The previous 256 total active global channel limit, zero forced chunk loading, HBM numeric 0/15 protocol and same-dimension range remain unchanged. Do not confuse delayed state replay with active unloaded redstone.
- No new HBM classes bundled or native solver changes.
- QA: migration from old NBT, empty list, duplicate, cap 32, row selection and quick toggle, scroll, server reconnect, two simultaneous remotes, client refresh and chunk reload.
