package io.github.jvfl2006.industrialelectrodynamics.solverlab;

import org.slf4j.Logger;

/** Contract between the numerical engine and the future IED topology owner.
 * One host and one solver per independent circuit; single owning thread.
 * Iteration hooks must retain the original traversal order for numerical parity.
 * The host provides existing state, not a second simulation.
 */
public interface MnaHost {
    // Same value as Power Grid 0.6.2 ElectricalNetwork.G_MIN.
    double G_MIN = 1e-8;
    int nodeCount();
    boolean isCouplingNode(int index);
    double previousValue(int index);
    void countUpdates(boolean enabled);
    Iterable<? extends IterationHook> innerHooks();
    boolean hasHooks();
    /** Native authority opts into componentwise backward-error validation. Legacy parity hosts remain unchanged. */
    default boolean scaleAwareResiduals(){return false;}
    /** Opt-in for exact linear superposition with full physical residual checks. */
    default boolean allowLinearResponseReuse(){return false;}
    /** Optional tighter absolute residual limit for a particular physical equation. */
    default double nativeAbsoluteResidualLimit(int row){return Double.POSITIVE_INFINITY;}
    int maxIterations(boolean hasHooks);
    void convergenceProblems(double residual, IMatrixAccess residualVector);
    Logger logger();
    boolean logsEnabled();

    interface IterationHook {
        default boolean safeguardedNewton(){return false;}
        /** Opt-in: arbitrary repeated trial stamps are reversible and must not
         * advance any accepted physical/control history. Both stamp modes
         * represent the same physical residual at the current state. */
        default boolean reversibleTrialStamps(){return false;}
        default void trialStamp(int iteration, boolean tangent){startIteration(iteration);}
        default void startIteration(int iteration) {}
        default void addResidual(IResidualAdder residual) {}
    }
}

