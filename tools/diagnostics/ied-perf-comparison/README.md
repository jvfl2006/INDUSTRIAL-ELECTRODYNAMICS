# 172.68 / 172.69 performance comparison

Both revisions are pinned; the harness is copied into each separate checkout.
One GitHub runner, same Java/Gradle versions, same topology, 128 maximum
substeps, same input states and query count. Quick: 40 warmup and 40 measured
intervals, one run per revision. Full: 160 + 200 intervals, three repetitions
per revision (A/B, B/A, A/B) and 4/16 independent full rooms. The paced lane
models a nominal 50 ms world tick, offers nonblocking START/END/late work on
the candidate, and records accepted electrical ticks and backlog separately.
It is NOT a dedicated Minecraft server, client, shader, or Spark benchmark.

The baseline drives NativeAuthoritySavedData.advance; the candidate drives its
actual submitRuntimeAdvance and nonblocking finalization protocol with empty
world-side callbacks. The throughput lane waits between intervals with parking,
counting elapsed wall time and coordinator work independently. Read queries are
performed in flight on the candidate and after solving on the baseline. No
world entities, RF receivers, Forge exchanges or real chunk I/O are simulated.
Coordinator allocation is thread-local (not whole JVM); GC time is whole JVM.
A failed converter, suspended island, missing accepted history, forced wait,
or divergent energy/SOC gate prevents publishing a misleading speedup. Raw
results can still be inspected for failed workloads. Heavy load is a low
resistance stress test, not a claim of exact nominal current or current limiting.

After the quick smoke: full run, then paired dedicated-server profiling on copies
of the same saved world, with identical Java/heap/mods/view distance and player
position. Warm up both worlds, run each scenario at least 5 minutes, collect
Spark CPU and tick reports (MSPT p50/p95/p99, TPS, allocation, GC, electrical lag),
and repeat in reversed order. Also compare the battery SOC, load energy, phase
voltages, currents, converter faults, and tick counts. Separate normal
autosaves, chunk loading, and structure changes from steady-state performance.
Never interpret coordinator active time as actual Minecraft MSPT or equate
reduced work with throughput if electrical intervals were skipped.
