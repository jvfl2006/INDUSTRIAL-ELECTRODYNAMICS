package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.api.CircuitConstruction;
import org.patryk3211.powergrid.electricity.base.IElectricEntity.CircuitBuilder;
import org.patryk3211.powergrid.electricity.sim.AbstractElectricWire;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
import org.patryk3211.powergrid.electricity.sim.node.INode;

/** Transparent adapter: preserves native builder, node identities, exact calls and order. */
final class PowerGridCircuitAccess implements CircuitConstruction<IElectricNode,AbstractElectricWire,INode> {
    private final CircuitBuilder builder;
    PowerGridCircuitAccess(CircuitBuilder builder){this.builder=builder;}
    @Override public void setTerminalCount(int count){builder.setTerminalCount(count);}
    @Override public IElectricNode terminalNode(int index){return builder.terminalNode(index);}
    @Override public IElectricNode addInternalNode(){return builder.addInternalNode();}
    @Override public void addWire(AbstractElectricWire wire){builder.add(wire);}
    @Override public void addComponent(INode component){builder.add(component);}
    @Override public void connect(float resistance,IElectricNode a,IElectricNode b){builder.connect(resistance,a,b);}
    @Override public void couple(float ratio,float resistance,IElectricNode p1,IElectricNode p2,IElectricNode s1,IElectricNode s2){builder.couple(ratio,resistance,p1,p2,s1,s2);}
}
