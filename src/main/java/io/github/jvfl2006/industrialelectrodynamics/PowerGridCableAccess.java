package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.api.PhysicalCableOperations;
import org.patryk3211.powergrid.electricity.wire.BaseWireEntity;
import org.patryk3211.powergrid.electricity.wire.WireEntity;
import org.patryk3211.powergrid.electricity.sim.special.TransmissionLinePart;

/** Exact maintenance operations from IndustrialCableRuntime, not a new cable lifecycle. */
final class PowerGridCableAccess implements PhysicalCableOperations<BaseWireEntity> {
    static final PowerGridCableAccess INSTANCE=new PowerGridCableAccess();
    private PowerGridCableAccess(){}
    @Override public void removeFailedConductor(BaseWireEntity cable){cable.kill();}
    @Override public void updateResistance(BaseWireEntity cable,java.util.function.DoubleSupplier targetOhms){
        if(!(cable instanceof WireEntity entity))return;
        var wire=entity.getWire();
        if(wire==null)return;
        double target=targetOhms.getAsDouble(),old=wire.getResistance();
        if(Math.abs(target-old)<=Math.max(1e-9,old*.001))return;
        // PG stores optimized series lines separately from their physical parts.
        // Update both; changing a part alone does not update the solver.
        if(wire instanceof TransmissionLinePart part){
            var line=part.getLine();
            if(line==null)return;
            double total=line.getResistance()+target-old;
            if(!Double.isFinite(total)||total<=0)return;
            part.setResistance(target);
            line.setResistance(total);
        }else wire.setResistance(target);
    }
}
