# 129.12 — transitional world bridge (diagnostic only)

The full game still uses the existing Power Grid backend. This build does not hand off ownership or modify live equipment, cable thermal states, arc/shock effects, block NBT or the live graph. It reads the existing IED checkpoint catalogue and saved Power Grid transmission parts on the server thread, copies their identities, terminal indices, positions, resistance and device payload, and builds an independent connected component. The embedded solver sees no native circuit objects.

A capture includes all connected saved cable parts from the selected block, including unloaded ones, or rejects unsupported/missing devices, failed conductors, non-block endpoints, non-IED cable profiles, invalid terminals and over-budget components. Limits: 128 devices / 256 cable parts. Captured topology, resistance and settings are frozen. Loaded checkpoints may be up to one checkpoint interval old; the capture is not a phase-synchronized measurement or a full replica of transient arcs, probes or other native temporary branches. No automatic migration or live writeback.

## Commands (operator only)

- /ied api engine world capture X Y Z — copy the saved cable-connected component rooted at the equipment master.
- /ied api engine world run 200 128 — advance the isolated copy for up to 200 actual server ticks, 128 substeps each. Optional substeps default to 128. No automatic indefinite simulation.
- /ied api engine world status — captured tick, device/cable/island counts, current view leases, solved/remaining ticks and faults.
- /ied api engine world voltage X Y Z 0 1 — instantaneous differential voltage, not RMS. No converged sample is explicitly absent.
- /ied api engine world cables X Y Z — list up to 12 incident cable IDs, captured resistance and signed instantaneous current.
- /ied api engine world current UUID — current of a captured cable.
- /ied api engine world clear — discard the copy. Sessions are also discarded when the dimension unloads.

Capture again after physical modifications or changed settings. View residency is observed only during the bounded diagnostic run; unloading views does not rebuild the independent graph. A failed run stops. No chunk tickets are created.

## Next exclusive ownership gate

Do not remove Power Grid or switch the live backend until there is a validated world adapter for all equipment and cable lifecycle, thermal evolution and conductor failures, meters, grounding, protection and external arc/contact branches. Old-save migration and independent EJML runtime packaging are still required. This bridge is deliberately a read-only real-world input path for validating the new engine before that handoff.
