package io.github.jvfl2006.industrialelectrodynamics.nativegrid;

import io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile;
import io.github.jvfl2006.industrialelectrodynamics.physics.PersistentSourceModel;
import io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings;
import java.util.*;

/** Authoritative dimension-level logical entities. Never references a world, chunk or vanilla entity.
 * All mutation is single-thread confined by the world adapter. */
public final class NativeGrid {
    public record Terminal(UUID id,CableGeometry.Point point){
        public Terminal{Objects.requireNonNull(id);Objects.requireNonNull(point);}
    }
    public record Cable(UUID id,UUID a,UUID b,CableProfile profile,double temperature,
                        boolean insulationFailed,boolean conductorFailed,double joules){
        public Cable{
            Objects.requireNonNull(id);Objects.requireNonNull(a);Objects.requireNonNull(b);Objects.requireNonNull(profile);
            if(a.equals(b)||!Double.isFinite(temperature)||temperature<-273.15||!Double.isFinite(joules)||joules<0)
                throw new IllegalArgumentException("Invalid cable");
        }
    }
    public record Load(UUID id,UUID a,UUID b,double resistance){
        public Load{
            Objects.requireNonNull(id);Objects.requireNonNull(a);Objects.requireNonNull(b);
            if(a.equals(b)||!Double.isFinite(resistance)||resistance<.001||resistance>1e9)
                throw new IllegalArgumentException("Invalid load");
        }
    }
    public record Source(UUID id,UUID a,UUID b,PersistentSourceModel.Snapshot state){
        public Source{Objects.requireNonNull(id);Objects.requireNonNull(a);Objects.requireNonNull(b);Objects.requireNonNull(state);
            if(a.equals(b))throw new IllegalArgumentException("Source terminals");}
    }
    public record Reading(double rmsVoltage,double rmsCurrent,double watts){}
    private static final class LiveSource {
        final UUID id,a,b;final PersistentSourceModel model=new PersistentSourceModel();
        LiveSource(Source s){id=s.id;a=s.a;b=s.b;model.restore(s.state);}
        Source snapshot(){return new Source(id,a,b,model.snapshot());}
    }
    private static final class Sample {
        double v2,i2,p;
        void add(double v,double i,double dt){v2+=v*v*dt;i2+=i*i*dt;p+=v*i*dt;}
        Reading reading(double dt){return new Reading(Math.sqrt(v2/dt),Math.sqrt(i2/dt),p/dt);}
    }
    private record Branch(UUID id,int a,int b,double r,LiveSource source){}
    private final NavigableMap<UUID,Terminal> terminals=new TreeMap<>();
    private final NavigableMap<UUID,Cable> cables=new TreeMap<>();
    private final NavigableMap<UUID,Load> loads=new TreeMap<>();
    private final NavigableMap<UUID,LiveSource> sources=new TreeMap<>();
    private final Map<Long,Set<UUID>> spatial=new HashMap<>();
    private final Map<UUID,CableGeometry> geometry=new HashMap<>();
    private final Map<UUID,Double> lengths=new HashMap<>();
    private Map<UUID,Reading> readings=Map.of();
    private long revision;
    public long revision(){return revision;}
    public List<Terminal> terminals(){return List.copyOf(terminals.values());}
    public List<Cable> cables(){return List.copyOf(cables.values());}
    public List<Load> loads(){return List.copyOf(loads.values());}
    public List<Source> sources(){return sources.values().stream().map(LiveSource::snapshot).toList();}
    public Optional<Terminal> terminal(UUID id){return Optional.ofNullable(terminals.get(id));}
    public Optional<Cable> cable(UUID id){return Optional.ofNullable(cables.get(id));}
    public Optional<Reading> reading(UUID id){return Optional.ofNullable(readings.get(id));}
    public CableGeometry geometry(UUID id){return Objects.requireNonNull(geometry.get(id),"Unknown cable");}
    public double resistance(UUID id){
        var c=Objects.requireNonNull(cables.get(id),"Unknown cable");
        return c.conductorFailed?Double.POSITIVE_INFINITY:c.profile.resistance(lengths.get(id),c.temperature);
    }
    private void unique(UUID id){
        if(terminals.containsKey(id)||cables.containsKey(id)||loads.containsKey(id)||sources.containsKey(id))
            throw new IllegalArgumentException("Duplicate logical entity ID");
    }
    private void ends(UUID a,UUID b){
        if(!terminals.containsKey(a)||!terminals.containsKey(b)||a.equals(b))throw new IllegalArgumentException("Missing terminal");
    }
    private void changed(){revision++;readings=Map.of();}
    public void addTerminal(Terminal t){unique(t.id);terminals.put(t.id,t);changed();}
    public void addCable(Cable c){
        unique(c.id);ends(c.a,c.b);
        var curve=CableGeometry.between(terminals.get(c.a).point,terminals.get(c.b).point);
        double length=curve.length();
        if(length>c.profile.maxSpan+1e-6)throw new IllegalArgumentException("Cable span exceeds profile");
        var chunks=curve.chunks();
        cables.put(c.id,c);geometry.put(c.id,curve);lengths.put(c.id,length);
        for(long key:chunks)spatial.computeIfAbsent(key,k->new HashSet<>()).add(c.id);
        changed();
    }
    public void addLoad(Load r){unique(r.id);ends(r.a,r.b);loads.put(r.id,r);changed();}
    public void addSource(Source s){unique(s.id);ends(s.a,s.b);sources.put(s.id,new LiveSource(s));changed();}
    public void configureSource(UUID id,SourceSettings s){Objects.requireNonNull(sources.get(id),"Unknown source").model.configure(s);changed();}
    public boolean removeCable(UUID id){
        if(cables.remove(id)==null)return false;
        for(long key:geometry.remove(id).chunks()){
            var set=spatial.get(key);set.remove(id);if(set.isEmpty())spatial.remove(key);
        }
        lengths.remove(id);changed();return true;
    }
    public boolean removeBranch(UUID id){
        if(removeCable(id))return true;
        if(loads.remove(id)!=null||sources.remove(id)!=null){changed();return true;}
        return false;
    }
    public boolean removeTerminal(UUID id){
        if(!terminals.containsKey(id))return false;
        for(var c:cables())if(c.a.equals(id)||c.b.equals(id))removeCable(c.id);
        loads.values().removeIf(r->r.a.equals(id)||r.b.equals(id));
        sources.values().removeIf(r->r.a.equals(id)||r.b.equals(id));
        terminals.remove(id);changed();return true;
    }
    public Set<UUID> inChunk(int x,int z){return Set.copyOf(spatial.getOrDefault(CableGeometry.chunkKey(x,z),Set.of()));}
    public Set<UUID> inChunks(int x,int z,int radius){
        if(radius<0||radius>64)throw new IllegalArgumentException("Chunk radius");
        var ids=new HashSet<UUID>();
        for(int i=x-radius;i<=x+radius;i++)for(int j=z-radius;j<=z+radius;j++)
            ids.addAll(spatial.getOrDefault(CableGeometry.chunkKey(i,j),Set.of()));
        return Set.copyOf(ids);
    }
    /** 20 Hz logical tick; AC samples at 2560 Hz. No loaded-chunk predicate.
     * Cable heating uses integrated I²dt, not an instantaneous AC sample. */
    public void tick(){
        if(terminals.isEmpty())return;
        var index=new HashMap<UUID,Integer>();int next=0;
        for(UUID id:terminals.keySet())index.put(id,next++);
        var branches=new ArrayList<Branch>();
        for(var c:cables.values())if(!c.conductorFailed)
            branches.add(new Branch(c.id,index.get(c.a),index.get(c.b),resistance(c.id),null));
        for(var r:loads.values())branches.add(new Branch(r.id,index.get(r.a),index.get(r.b),r.resistance,null));
        for(var s:sources.values())branches.add(new Branch(s.id,index.get(s.a),index.get(s.b),0,s));
        int substeps=sources.values().stream().anyMatch(s->s.model.settings().rms()>0)?128:1;
        final double dt=.05/substeps;
        var samples=new HashMap<UUID,Sample>();for(var b:branches)samples.put(b.id,new Sample());
        NativeNodalSolver solver=null;double[] lastR=null;
        for(int step=0;step<substeps;step++){
            var r=new double[branches.size()];var emf=new double[r.length];
            var pending=new PersistentSourceModel.Step[r.length];var rhs=new double[index.size()];
            for(int j=0;j<r.length;j++){
                var b=branches.get(j);
                if(b.source!=null){var q=b.source.model.begin(dt);pending[j]=q;r[j]=q.resistance();emf[j]=q.voltage();}
                else r[j]=b.r;
                double injection=emf[j]/r[j];rhs[b.a]+=injection;rhs[b.b]-=injection;
            }
            if(solver==null||!Arrays.equals(lastR,r)){
                var edges=new ArrayList<NativeNodalSolver.Edge>(r.length);
                for(int j=0;j<r.length;j++){var b=branches.get(j);edges.add(new NativeNodalSolver.Edge(b.a,b.b,r[j]));}
                solver=new NativeNodalSolver(index.size(),edges);lastR=r;
            }
            double[] v=solver.solve(rhs);
            for(int j=0;j<r.length;j++){
                var b=branches.get(j);double voltage=v[b.a]-v[b.b],current=(voltage-emf[j])/r[j];
                if(b.source!=null)b.source.model.finish(pending[j],true,voltage,-current);
                samples.get(b.id).add(voltage,b.source==null?current:-current,dt);
            }
        }
        var out=new HashMap<UUID,Reading>();samples.forEach((id,s)->out.put(id,s.reading(.05)));
        for(var c:new ArrayList<>(cables.values())){
            double len=lengths.get(c.id);double heat=c.conductorFailed?0:samples.get(c.id).i2*resistance(c.id);
            double capacity=c.profile.thermalCapacity(len);
            // Natural convection approximation (10 W/m²/K), no radiation or wind model yet.
            double radius=Math.sqrt(c.profile.areaMm2*1e-6/Math.PI);
            double cooling=10*2*Math.PI*radius*len;
            double temperature=c.temperature+(heat-cooling*(c.temperature-20)*.05)/capacity;
            double melting=c.profile.material==CableProfile.Material.COPPER?1085:660;
            boolean broken=c.conductorFailed||temperature>=melting;
            boolean bare=c.insulationFailed||c.profile.insulated&&temperature>=c.profile.insulationTemperature;
            cables.put(c.id,new Cable(c.id,c.a,c.b,c.profile,temperature,bare,broken,c.joules+heat));
            if(broken)out.remove(c.id);
        }
        readings=Map.copyOf(out);revision++;
    }
}
