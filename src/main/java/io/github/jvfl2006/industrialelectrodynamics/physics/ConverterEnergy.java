package io.github.jvfl2006.industrialelectrodynamics.physics;

/** Energy ledger for an averaged converter. Only accepted DC input can
 * charge the finite buffer; AC export is bounded by stored energy.
 * Returned loss includes conversion and rejected input (if already drawn).
 * The game adapter must account for actual solved power at both ports.
 */
public final class ConverterEnergy {
    private ConverterEnergy(){}
    public record Step(double storedJ,double deliveredJ,double dissipatedJ){}
    /** Conservative reservation forfeiture when solved work is unknown.
     * Reserved energy is unverified, not a measured thermal loss. */
    public static double afterUnresolvedExport(double stored,double plannedExport,double efficiency){
        if(!Double.isFinite(stored)||stored<0||!Double.isFinite(plannedExport)||plannedExport<0||
            !Double.isFinite(efficiency)||efficiency<=0||efficiency>1)throw new IllegalArgumentException("Invalid reservation");
        return Math.max(0,stored-plannedExport/efficiency);
    }
    public static Step step(double storedJ,double capacityJ,double inputJ,double requestedJ,
                            double efficiency) {
        return step(storedJ,capacityJ,inputJ,requestedJ,efficiency,0);
    }
    public static Step step(double storedJ,double capacityJ,double inputJ,double requestedJ,double efficiency,double extraLossJ) {
        if(!Double.isFinite(extraLossJ)||extraLossJ<0||!Double.isFinite(storedJ)||!Double.isFinite(capacityJ)||!Double.isFinite(inputJ)
            ||!Double.isFinite(requestedJ)||!Double.isFinite(efficiency)
            ||storedJ<0||capacityJ<storedJ||inputJ<0||requestedJ<0||efficiency<=0||efficiency>1)
            throw new IllegalArgumentException("Invalid energy step");
        double available=storedJ+inputJ;
        if(!Double.isFinite(available))throw new IllegalArgumentException("Energy overflow");
        double conduction=Math.min(available,extraLossJ);
        double delivered=Math.min(requestedJ,(available-conduction)*efficiency);
        double used=delivered/efficiency+conduction;
        double rest=Math.max(0,available-used);
        double stored=Math.min(capacityJ,rest);
        return new Step(stored,delivered,Math.max(0,available-delivered-stored));
    }
}
