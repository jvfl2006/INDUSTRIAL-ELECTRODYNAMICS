package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IElectricNode;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IOuterHook;

/** Native binding only; all control and accounting lives in LeadChargerModel. */
final class EmbeddedLeadChargerCircuit {
    private EmbeddedLeadChargerCircuit(){}
    static void build(EmbeddedCircuitAccess b,LeadChargerModel model){
        b.setTerminalCount(4);
        var inP=b.terminalNode(0);var inN=b.terminalNode(1);var outP=b.terminalNode(2);var outN=b.terminalNode(3);
        var output=new EmbeddedChargerOutputWire(outP,outN);b.addWire(output);b.connect(1e8f,inN,outN);
        class Input extends EmbeddedInverterPortWire implements IOuterHook{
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
        b.addWire(new Input(inP,inN));
    }
}
