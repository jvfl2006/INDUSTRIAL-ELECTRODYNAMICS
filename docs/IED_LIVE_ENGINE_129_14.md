# 129.14 — opt-in live embedded Java solver

This build includes the first live backend adapter. To activate in a **copy** of a world, add JVM flag `-Died.embeddedLiveJava=true` before Minecraft starts and select JAVA (not NATIVE) in the existing Power Grid solver configuration. Restart rather than switching in a running circuit. The two mixins intercept the default Java constructor and the JAVA enum factory. NATIVE remains intact, and with the JVM flag unset the existing backend is unchanged. `/ied api engine live` reports opt-in status and created/active solver instances and executed substeps. A nonzero active instance count and increasing substep count are required evidence that real networks are using the embedded solver. Automated tests directly instantiate the adapter with actual native equipment and compare against original Java; they do not launch Minecraft or verify mixin injection at runtime.

The same native network owns the same nodes, branches, state, residual callbacks, topology, electrical settings, world effects and meters; only the numerical IMNA implementation changes. Native MNA is not replaced or claimed equivalent. The opt-in does not solve the chunk bootstrap issue in the still-native topology.

The independent logical grid also supports passive cable measurement windows at actual MNA substeps using the original SignalSampler: RMS, DC, frequency, active/apparent power and PF. Commands after /ied api engine world: monitor UUID, meter UUID, unmonitor UUID. These refer to the isolated captured network, not the DM300 or physical block. No extra solves or test load. Topology changes reset measurement windows.

Remaining blockers: physical cable and block ownership/registration, world effects and instruments independent of native classes, exclusive permanent topology handoff, complete legacy save migration, independent EJML packaging and native acceleration. No claim of full removal of Power Grid. Existing playable versions preserved.

## Consolidation preview

The embedded engine is enabled by default and the solver factory routes configured backends to it. Set `-Died.embeddedLiveJava=false` only for explicit diagnostic rollback. Runtime backend switching and Minecraft startup remain unverified; the adapter reports JAVA and still requires PG topology. This is not a standalone release. Preserve the 129.14 and native130 branches; do not install the reduced native130 prototype over an existing world.
