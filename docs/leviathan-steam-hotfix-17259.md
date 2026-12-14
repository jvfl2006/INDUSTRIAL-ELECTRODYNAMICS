# Leviathan steam transfer 172.59: urgent mass-conserving HBM fix

Base: previously built 172.58 collector branch; deliberately excludes unvalidated 172.58.1 collector GUI/collision experiments. New code is confined to Leviathan exhaust accounting plus tests, packaging and documentation.

## Root cause verified in user-provided HBM 0.3.0-beta.2 JAR

HBM `ForgeFluidHandlerAdapter.getFluidAvailable` performs `IFluidHandler.drain(Integer.MAX_VALUE,SIMULATE)`. Its `useUpFluid` first performs `drain(amount,SIMULATE)`, then `drain(amount,EXECUTE)`. HBM FluidNet credits receivers before debiting providers; `useUpFluid` has no actual-drain return value. Prior `claimExhaustNozzle` locked one of three outlets for a whole server tick at the very first SIMULATE query. Other physical outlets were denied, causing the second turbine exhaust to retain its converted 100000 mB.

Removing the lease without replacing it would cause HBM to advertise the shared steam tank **three times**, allowing receivers to accept fluid that the source cannot debit. This build instead introduces non-overlapping per-tick quotas for the three exhaust nozzles. The sum of their advertisements is exactly the available inventory at the first server-side query per tick, and each port's advertised amount is stable until its own successful EXECUTE. SIMULATE never changes quota. Connected outlet detection considers actually adjacent block entities; single connected nozzle gets entire inventory, multiple connected nozzles share it, with rounding remainders rotated across ticks. If none is detected, quotas conservatively split across all three for direct third-party Forge consumers.

The real steam tank remains the sole source of fluid. Actual `LeviathanFluidPort.drain` executes before the per-port quota is debited; Forge reads/simulations are bounded by the same quota. No steam is invented, the original fluid registry IDs are unchanged, all three nozzles remain usable, no world NBT migration is necessary. Do not substitute a first-SIMULATE winner in a later optimization.

## Regression coverage

* One connected nozzle moves all 100000 mB; all three nozzles move exactly 100000 mB in total.
* Repeated SIMULATE calls never reserve the outlet or reduce advertised amount.
* Disconnected outlet receives zero when another connected port is known; 1 mB remainder rotation eventually drains via every port.
* The user's full 1000 ULTRA -> 10000 SUPER -> 100000 DENSE -> 1000000 NORMAL three-turbine chain, including HBM order receiver-credit-before-provider-debit, is tested in a headless circuit model.
* Legacy collector contents and all other IED machines remain intact.

## Important boundaries

This patch fixes the demonstrated incorrect exhaust lease and a shared-reservoir over-advertisement risk, and is validated by CI. The actual HBM+Forge pipe-net lifecycle, multiplayer, and shader use require in-game verification. The underlying HBM protocol credits receiver before provider debit, so untracked external drains/relief between advertisement and debit remain a possible race. If that occurs, it must be solved by an atomic transaction mechanism, not by reverting to a SIMULATE lease.
