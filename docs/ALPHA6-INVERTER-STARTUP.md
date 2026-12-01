# Converter startup and diagnostics

- Both inverter variants use a bounded precharge (5 A requested), settle window, 10% reserve target and 100 ms AC amplitude ramp. Actual solved input only credits the ledger. Input draw follows output demand rather than immediately requesting rated current.
- A nonconverged step credits no input and debits the maximum possible AC export from the previously stored reserve. Output is held off during recovery; a continuous 150 ms failure latches INV-001. This avoids tripping on short topology warmup and preserves a conservative energy budget. The debited uncertain energy is not reported as measured heat.
- INV-002 invalid AC power, INV-003 energy deficit (J), INV-004 overheat (index), INV-005 unsupported frequency at solver time step (Hz), INV-006 invalid DC sample. RECT-001 overheat, RECT-002 overcurrent (A). Cause and values persist in NBT. Old saved faults have no recorded cause; reset and reproduce.
- DC voltage limiting and precharge are operational states, not fake trips. The 94% efficiency and rated current limits remain unchanged.
- In-game regression required with the actual three-phase rectifier, 1 mF capacitor, 5-ohm source series resistance, and 24/127 V 50 Hz output. Original fault was not instrumented, so the exact cause is not proven.
