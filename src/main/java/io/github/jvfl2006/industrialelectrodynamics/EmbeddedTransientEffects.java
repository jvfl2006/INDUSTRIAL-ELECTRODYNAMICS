package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;

/** Transient, solver-owned passive loads. No world callbacks, chunk loads,
 * entity persistence or synthetic energy. Caller must validate world geometry.
 * These objects belong to one solver island; topology changes retire them. */
final class EmbeddedTransientEffects implements AutoCloseable {
    static final int MAX_CONTACTS=256,MAX_ARCS=64,MAX_PORTS=8;
    record ContactSpec(UUID entity,List<EmbeddedPermanentGrid.Terminal> ports,ContactPhysics.Path path,
                       ExposureProfile.Gear gear,double soil,double coupling,boolean suit){
        ContactSpec{
            Objects.requireNonNull(entity);Objects.requireNonNull(path);Objects.requireNonNull(gear);
            ports=List.copyOf(new LinkedHashSet<>(ports));
            if(ports.isEmpty()||ports.size()>MAX_PORTS||!Double.isFinite(soil)||soil<0||soil>1
                ||!Double.isFinite(coupling)||coupling<=0||coupling>1)
                throw new IllegalArgumentException("invalid contact");
            if(soil==0&&ports.size()<2||path==ContactPhysics.Path.STEP&&(ports.size()!=1||soil==0))
                throw new IllegalArgumentException("no return path");
        }
    }
    record ArcSpec(UUID id,EmbeddedPermanentGrid.Terminal a,EmbeddedPermanentGrid.Terminal b,
                   ArcPhysics.Gap gap,double returnOhms){
        ArcSpec{
            Objects.requireNonNull(id);Objects.requireNonNull(a);Objects.requireNonNull(gap);
            if(a.equals(b)||!Double.isFinite(returnOhms)||returnOhms<0||returnOhms>GridProtection.OPEN_R/2)
                throw new IllegalArgumentException("invalid arc");
        }
    }
    record ContactSample(UUID entity,double joules,double bodyJ,double hz,ContactPhysics.Path path,ExposureProfile.Gear gear){}
    record ArcSample(UUID id,double channelJ,double returnJ,boolean live){
        boolean emits(){return Double.isFinite(channelJ)&&channelJ>0;}
    }
    record Frame(List<ContactSample> contacts,List<ArcSample> arcs){
        Frame{contacts=List.copyOf(contacts);arcs=List.copyOf(arcs);}
    }
    private static final class Contact implements AutoCloseable {
        final ContactSpec spec;final ElectricalNetwork network;
        final FloatingNode body=new FloatingNode();FloatingNode suitNode;
        final List<EmbeddedContactWire> hand=new ArrayList<>(),suit=new ArrayList<>();
        EmbeddedContactWire earth,suitEarth;
        Contact(ContactSpec spec,ElectricalNetwork network,List<IElectricNode> nodes){
            this.spec=spec;this.network=network;
            try{
                network.addNode(body);
                if(spec.suit()){suitNode=new FloatingNode();network.addNode(suitNode);}
                for(var node:nodes){
                    hand.add(add(node,body,ExposureProfile.resistance(spec.gear(),false,spec.path(),spec.coupling())));
                    if(suitNode!=null)suit.add(add(node,suitNode,suitResistance(spec.coupling())));
                }
                if(spec.soil()>0){
                    double c=spec.coupling()*Math.sqrt(spec.soil());
                    earth=add(body,null,ExposureProfile.resistance(spec.gear(),true,spec.path(),c));
                    if(suitNode!=null)suitEarth=add(suitNode,null,suitResistance(c));
                }
                network.setDirty();
            }catch(RuntimeException|LinkageError ex){close();throw ex;}
        }
        private double suitResistance(double c){var g=spec.gear();return ContactPhysics.suitResistance(new ContactPhysics.Gear(false,false,g.wet(),g.continuity()),c);}
        private EmbeddedContactWire add(IElectricNode a,IElectricNode b,double r){var w=new EmbeddedContactWire(a,b,r);network.addWire(w);return w;}
        ContactSample drain(){
            double all=0,bodyJ=0,hz=Double.NaN;
            for(var w:hand){double j=w.model.drain();all+=j;bodyJ+=ExposureProfile.bodyShare(j,spec.gear(),false,spec.path());if(Double.isFinite(w.model.frequency()))hz=w.model.frequency();}
            if(earth!=null){double j=earth.model.drain();all+=j;bodyJ+=ExposureProfile.bodyShare(j,spec.gear(),true,spec.path());}
            for(var w:suit)all+=w.model.drain();
            if(suitEarth!=null)all+=suitEarth.model.drain();
            return new ContactSample(spec.entity(),all,bodyJ,hz,spec.path(),spec.gear());
        }
        public void close(){
            for(var w:hand)remove(w);for(var w:suit)remove(w);remove(earth);remove(suitEarth);
            if(body.getNetwork()!=null)body.remove();if(suitNode!=null&&suitNode.getNetwork()!=null)suitNode.remove();network.setDirty();
        }
    }
    private record Arc(ArcSpec spec,EmbeddedArcChannelWire wire){}
    private final ElectricalNetwork network;
    private final Map<UUID,Contact> contacts=new LinkedHashMap<>();
    private final Map<UUID,Arc> arcs=new LinkedHashMap<>();
    private final Map<UUID,Long> contactLeases=new HashMap<>(),arcLeases=new HashMap<>();
    EmbeddedTransientEffects(ElectricalNetwork network){this.network=network;}
    boolean contact(ContactSpec spec,List<IElectricNode> nodes,long tick){
        var old=contacts.get(spec.entity());
        if(old!=null&&old.spec.equals(spec)){contactLeases.put(spec.entity(),tick);return false;}
        if(old==null&&contacts.size()>=MAX_CONTACTS)throw new IllegalStateException("contact capacity");
        var next=new Contact(spec,network,nodes);
        if(old!=null)old.close();
        contacts.put(spec.entity(),next);contactLeases.put(spec.entity(),tick);return true;
    }
    boolean arc(ArcSpec spec,IElectricNode a,IElectricNode b,double peak,long tick){
        var old=arcs.get(spec.id());
        if(old!=null){
            if(!old.spec.a().equals(spec.a())||!Objects.equals(old.spec.b(),spec.b()))throw new IllegalArgumentException("arc identity changed");
            arcLeases.put(spec.id(),tick);
            if(old.spec.equals(spec))return false;
            old.wire.gap(spec.gap());old.wire.returnResistance(spec.returnOhms());arcs.put(spec.id(),new Arc(spec,old.wire));return true;
        }
        if(arcs.size()>=MAX_ARCS)throw new IllegalStateException("arc capacity");
        for(var other:arcs.values()){
            var s=other.spec;
            if(s.a().equals(spec.a())&&Objects.equals(s.b(),spec.b())||s.a().equals(spec.b())&&Objects.equals(s.b(),spec.a()))
                throw new IllegalArgumentException("duplicate arc path");
        }
        if(!ArcPhysics.canStrike(peak,spec.gap()))throw new IllegalArgumentException("insufficient strike voltage");
        var wire=new EmbeddedArcChannelWire(a,b,spec.gap());wire.returnResistance(spec.returnOhms());wire.initialVoltage(peak);
        network.addWire(wire);network.setDirty();arcs.put(spec.id(),new Arc(spec,wire));arcLeases.put(spec.id(),tick);return true;
    }
    String timelineDiagnostic(){
        var out=new StringBuilder();
        for(var arc:arcs.values())out.append(" arc={").append(arc.spec()).append(",current_A=").append(arc.wire().current()).append("}");
        for(var contact:contacts.values())out.append(" contact={").append(contact.spec).append("}");
        return out.toString();
    }
    boolean empty(){return contacts.isEmpty()&&arcs.isEmpty();}
    boolean hasContact(UUID id){return contacts.containsKey(id);}
    boolean hasArc(UUID id){return arcs.containsKey(id);}
    Set<UUID> arcIds(){return Set.copyOf(arcs.keySet());}
    Set<UUID> contactIds(){return Set.copyOf(contacts.keySet());}
    void removeContact(UUID id){contactLeases.remove(id);var c=contacts.remove(id);if(c!=null)c.close();}
    void removeArc(UUID id){arcLeases.remove(id);var a=arcs.remove(id);if(a!=null){remove(a.wire);network.setDirty();}}
    /** Geometry/entity evidence is valid for one logical solve tick only. */
    void expire(long tick){
        for(var id:List.copyOf(contactLeases.keySet()))if(contactLeases.get(id)<tick)removeContact(id);
        for(var id:List.copyOf(arcLeases.keySet()))if(arcLeases.get(id)<tick)removeArc(id);
    }
    Frame drain(){
        var cs=new ArrayList<ContactSample>();var as=new ArrayList<ArcSample>();
        for(var c:contacts.values())cs.add(c.drain());
        for(var it=arcs.entrySet().iterator();it.hasNext();){
            var a=it.next().getValue();var energy=a.wire.model.drain();boolean live=a.wire.live();
            as.add(new ArcSample(a.spec.id(),energy.channelJ(),energy.returnJ(),live));
            if(!live){arcLeases.remove(a.spec.id());remove(a.wire);network.setDirty();it.remove();}
        }
        return new Frame(cs,as);
    }
    private static void remove(AbstractElectricWire w){if(w!=null&&w.getNetwork()!=null)w.remove();}
    @Override public void close(){
        for(var c:contacts.values())c.close();contacts.clear();
        for(var a:arcs.values())remove(a.wire);arcs.clear();contactLeases.clear();arcLeases.clear();network.setDirty();
    }
}

