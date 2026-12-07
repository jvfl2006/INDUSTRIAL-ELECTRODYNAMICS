# Build 132: independent mechanics foundation (experimental)

The native Java core uses rad/s, N m, kg m², W and J; RPM is a presentation and save format.
The Create adapter's explicit calibration is pi/2 N m per SU/RPM, not a physical definition of SU.
The clutch torque limit is independent of the current SU reservation. The adapter publishes
the torque actually applied, counts its old reservation back once, and limits it against remaining
network capacity. No patches, mixins or configuration changes to Create are introduced.

RigidShaftTrain solves ideal connected transmission ratios, reflected inertia, torques, bearing
drag and shaft-specific overspeed reports. Its API is independent of Minecraft/Create. It is not
yet a world block network: native shaft and gearbox block registration, chunk persistence,
rendering, native drives, and integration of the graph with generator assemblies are still needed.
The existing legacy rotor hardware remains rated at 272 RPM until its limits and render/safety
behavior are validated. Create remains a required runtime dependency in this branch because
existing block and block-entity classes still directly inherit from Create.

The generator still samples electrical and mechanical state at the game tick boundary.
The SI update limits a stale braking torque to zero speed instead of reversing numerically;
this is not a fully implicit coupled electrical/mechanical solver, nor proof of complete
energy conservation in extreme transients. Validate motoring, current reversal, stall,
multi-clutch capacity, save/load, and thermal/energy balance in-game before releasing.
