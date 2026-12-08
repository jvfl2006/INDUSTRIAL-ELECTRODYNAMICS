package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.api.CircuitConstruction;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Builds a device's circuit without a block entity or world. External terminals
 * are supplied by the future topology owner; this object owns only internal
 * nodes and branches. Build first, attach once, detach before rebuilding.
 */
final class EmbeddedCircuitAccess implements CircuitConstruction<IElectricNode,AbstractElectricWire,INode> {
    private final List<IElectricNode> terminals;
    private final List<INode> internal = new ArrayList<>();
    private final List<AbstractElectricWire> wires = new ArrayList<>();
    private ElectricalNetwork network;
    private boolean declared;
    private boolean sealed;

    EmbeddedCircuitAccess(List<? extends IElectricNode> terminals) {
        this.terminals=List.copyOf(terminals);
        var seen=java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<IElectricNode,Boolean>());
        for(var node:this.terminals) if(!seen.add(node)) throw new IllegalArgumentException("Duplicate terminal identity");
    }
    static EmbeddedCircuitAccess isolated(int count) {
        if(count<0)throw new IllegalArgumentException("negative terminal count");
        var nodes=new ArrayList<IElectricNode>();
        for(int i=0;i<count;i++)nodes.add(new FloatingNode());
        return new EmbeddedCircuitAccess(nodes);
    }
    private void building(){if(sealed)throw new IllegalStateException("circuit already sealed");}
    @Override public void setTerminalCount(int count){
        building();
        if(count!=terminals.size())throw new IllegalArgumentException("terminal count mismatch: "+count+" != "+terminals.size());
        declared=true;
    }
    @Override public IElectricNode terminalNode(int i){return terminals.get(i);}
    @Override public IElectricNode addInternalNode(){var n=new FloatingNode();addComponent(n);return n;}
    @Override public void addWire(AbstractElectricWire w){building();wires.add(Objects.requireNonNull(w));}
    @Override public void addComponent(INode n){building();internal.add(Objects.requireNonNull(n));}
    @Override public void connect(double resistance,IElectricNode a,IElectricNode b){addWire(new ElectricWire(resistance,a,b));}
    @Override public void couple(double ratio,double resistance,IElectricNode p1,IElectricNode p2,IElectricNode s1,IElectricNode s2){
        addComponent(TransformerCoupling.create(ratio,resistance,p1,p2,s1,s2));
    }
    List<IElectricNode> terminals(){return terminals;}
    List<INode> internal(){return List.copyOf(internal);}
    List<AbstractElectricWire> wires(){return List.copyOf(wires);}
    void attach(ElectricalNetwork target){
        Objects.requireNonNull(target);
        if(network!=null||sealed||!declared)throw new IllegalStateException("invalid circuit attachment");
        for(var n:terminals)if(n.getNetwork()!=target)throw new IllegalStateException("terminal not owned by target");
        for(var n:internal)if(n.getNetwork()!=null)throw new IllegalStateException("internal node already owned");
        for(var w:wires)if(w.getNetwork()!=null)throw new IllegalStateException("wire already owned");
        sealed=true;network=target;
        try {
            // Matches detached Power Grid builder binding order: nodes, then branches.
            for(var n:internal)target.addNode(n);
            for(var w:wires)target.addWire(w);
            target.setDirty();
        } catch(RuntimeException ex) {
            detach();
            throw ex;
        }
    }
    void detach(){
        var n=network;
        if(n==null)return;
        for(var w:wires)if(w.getNetwork()==n)w.remove();
        for(int i=internal.size()-1;i>=0;i--)if(internal.get(i).getNetwork()==n)internal.get(i).remove();
        n.setDirty();network=null;
    }
}
