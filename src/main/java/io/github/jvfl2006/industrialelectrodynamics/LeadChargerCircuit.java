package io.github.jvfl2006.industrialelectrodynamics;
import org.patryk3211.powergrid.electricity.base.IElectricEntity.CircuitBuilder;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
import org.patryk3211.powergrid.electricity.sim.solver.IOuterHook;

/** Legacy binding only; all control and accounting lives in LeadChargerModel. */
final class LeadChargerCircuit {
    private LeadChargerCircuit(){}
    static void build(CircuitBuilder b,LeadChargerModel model){
        b.setTerminalCount(4);
        var inP=b.terminalNode(0);var inN=b.terminalNode(1);var outP=b.terminalNode(2);var outN=b.terminalNode(3);
        var output=new ChargerOutputWire(outP,outN);b.add(output);b.connect(1e8f,inN,outN);
        class Input extends InverterPortWire implements IOuterHook{
            Input(IElectricNode p,IElectricNode n){super(p,n);}
            @Override public void preSolve(){
                if(getNetwork()==null)return;
                var ports=model.prepare(getNetwork().getDeltaTime());
                output.configure(ports.target(),ports.limit());configure(0,ports.inputResistance(),ports.inputAmps());
            }
            @Override public void postUpperSolve(){
                if(getNetwork()==null)return;
                model.finish(getNetwork().getDeltaTime(),isConverged(),inP.getVoltage()-inN.getVoltage(),
                    orientedCurrent(),outP.getVoltage()-outN.getVoltage(),output.orientedCurrent());
            }
        }
        b.add(new Input(inP,inN));
    }
}
