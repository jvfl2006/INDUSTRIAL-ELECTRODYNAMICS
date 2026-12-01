package io.github.jvfl2006.industrialelectrodynamics.physics;

/**
 * Series R-L and R-C Norton companion models using the implicit trapezoidal rule.
 * Sign convention: v = V(A)-V(B), i positive from A to B.
 * State voltage is across the reactive element alone (not across the series R).
 * History must only be committed after a successful network solve.
 */
public final class ReactiveCompanion {
    private ReactiveCompanion() {}
    public enum Kind { INDUCTOR, CAPACITOR }
    public record State(double voltage, double current) {
        public static final State ZERO = new State(0, 0);
        public boolean finite() { return Double.isFinite(voltage) && Double.isFinite(current); }
    }
    /** Missing history during superclass construction represents an unenergized component. */
    public static State initialState(State state) {
        return state != null && state.finite() ? state : State.ZERO;
    }
    public static double reactanceStep(Kind kind, double value, double dt) {
        return kind == Kind.INDUCTOR ? 2 * value / dt : dt / (2 * value);
    }
    public static double conductance(Kind kind, double value, double resistance, double dt) {
        return 1 / (resistance + reactanceStep(kind, value, dt));
    }
    public static double historyCurrent(Kind kind, double value, double resistance, double dt, State prev) {
        double k = reactanceStep(kind, value, dt);
        // i_n = G * (v_n + k*i_prev + vL_prev), for L.
        // i_n = G * (v_n - k*i_prev - vC_prev), for C.
        prev=initialState(prev);
        double history = k * prev.current() + prev.voltage();
        return (kind == Kind.INDUCTOR ? history : -history) / (resistance + k);
    }
    public static State advance(double terminalVoltage, double current, double resistance) {
        return new State(terminalVoltage - resistance * current, current);
    }
    public static double energy(Kind kind, double value, State state) {
        double x = kind == Kind.INDUCTOR ? state.current() : state.voltage();
        return 0.5 * value * x * x;
    }
}
