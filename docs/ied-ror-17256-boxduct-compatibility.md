# IED 172.56 | Original HBM ROR + universal box fluid duct bridge

Status: EXPERIMENTAL. The changes in this branch require Forge production and
real-world in-game verification before the fix is called complete.

## User-observed symptom
- Official HBM Modernized v0.3.0-beta.2 fine Fluid Duct can exchange steam
  with Leviathan.
- Large Universal Fluid Duct / Box Duct cannot attach/transfer properly.

## Verified against the original user-submitted binary
`hbm_m-0.3.0-beta.2+1.20.1-forge(6).jar`:
- `FluidDuctBlockEntity` discovers neighboring Forge `IFluidHandler`
  automatically and registers `ForgeFluidHandlerAdapter`.
- `BoxDuctBlock#connects(BlockGetter,BlockPos,Direction)` checks the
  neighboring block entity against native `IFluidConnectorMK2`, with no
  Forge fallback.
- `BoxDuctBlockEntities.Pipe` inherits
  `PaintableDuctBlockEntity.serverTick`, which creates HBM network nodes but
  does NOT register adjacent Forge machines.
- `ForgeFluidHandlerAdapter` is public and has a constructor
  `(Level,BlockPos,Direction,Fluid)`, and inherited
  `trySubscribe/tryProvide(Fluid,Level,BlockPos,Direction)` methods.
- None of these HBM classes is bundled in the distributable IED JAR.

## Native, non-destructive solution
1. Optional Mixin `HbmBoxDuctConnectionMixin` adds a Box Duct arm only when
   a formed Leviathan actual INLET (UP) or EXHAUST (DOWN) machine endpoint is
   adjacent and the box duct's configured grade is an HBM steam fluid.
   Every original HBM `connects` path is untouched.
2. Server-side `IedHbmBoxDuctBridge` checks those actual machine faces and
   invokes original HBM `ForgeFluidHandlerAdapter` methods reflectively.
   HBM remains optional and the native pipe network handles the transfer.
   No new tank, teleportation, buffer or synthetic transfer step is created.
3. Cached adapter identity is keyed by loaded machine port and the real
   adjacent Box Duct; changes of pipe block or configured fluid invalidate it.
4. The previous shared-exhaust lease is kept: multiple HBM pipes observing
   the same Leviathan tank must not multiply or independently advertise it.
5. The ROR bridge from 172.55 is preserved. Original HBM Reader, Controller,
   Sender, Receiver, Gauge, Graph, Numitron and indicator blocks are reused;
   no new decorative IED display is required.

## Compatibility boundaries
- **Steam**: Box Duct in FLUID mode and painted with the required HBM steam
  grade. Smoke EXHAUST Box Duct is not a replacement for steam pipes.
- **Ports**: UP of a real INLET part receives steam; DOWN of an EXHAUST part
  sends steam. Other faces or decorative/structural parts are rejected.
- **Mod presence**: if HBM is absent, no original HBM class is linked by IED;
  its Mixin is skipped and the optional bridge does nothing.
- **HBM version**: the reflection ABI is verified against beta.2 only.
- **Persistence**: no registration IDs, NBT or physical turbine blocks changed.

## Test matrix
1. Production HBM beta.2 + IED 172.56: build fully formed Leviathan.
2. Paint/identify Universal Fluid Duct / Box Duct to `ultrahotsteam`,
   `superhotsteam`, `hotsteam`, `steam`, or `spentsteam`, as appropriate.
3. Connect from beneath/above the corresponding real port. Confirm both
   visible joint and physical Forge-to-HBM fluid movement. For confirmation,
   compare inlet/exhaust GUI inventories and downstream tank inventories.
4. Verify strict refusal on the wrong face, wrong grade, smoke/cable box duct,
   and arbitrary structural cells.
5. Repeat 1000 mB ULTRA through four turbines and HBM condensers, with 1,
   2 and 3 connected exhaust nozzles. Confirm NO multiplication of mass.
6. Verify normal fine Fluid Duct still works and mixed pipe networks do not
   double-consume or overwrite fluid.
7. Reload chunks and world; repaint ducts in-place and validate reconnection.
8. Test original HBM ROR Reader/Controller on IED turbines, generators,
   transformers, converters, instrumentation; verify missing signals stay
   absent and remote functions use the original machine interlocks.
9. Verify optional dependency: start IED on Forge server *without* HBM.
10. Inspect shader performance (Oculus/Embeddium + Complementary) and full
    Minecraft client/server startup, especially Mixin application.

## Acceptance
Passing bytecode ABI checks, JUnit and reobfuscated build are necessary,
not sufficient. Full compatibility is accepted only after live in-game
transfer and mass accounting tests.
