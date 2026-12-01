# Laboratory reactor shutdown

DEV 49.1 in-game test: 127 V phase-neutral, 60 Hz, three 100 ohm + 0.1 H series branches in star. After DC supply loss, the inverter reported WAITING FOR DC INPUT, zero input/output power, but residual line voltages decayed slowly. An independent scope measured 0.019 V RMS at 640 Hz (Nyquist at dt=0.78125 ms).

Enable the existing RingingGuard for laboratory inductors and call the parent preSolve hook. It detects persistent alternating voltage increments, temporarily switches to backward Euler, then resumes trapezoidal integration. Current history is retained. Capacitors and transformer settings are unchanged. Regression exercises the real MNA network with an inverter port, series resistor and inductor. In-game retest remains required. The inverter DC-link reserve still has no passive discharge model.
