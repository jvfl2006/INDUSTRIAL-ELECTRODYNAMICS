package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
/** Physical grouping of native excitation sections, followed by one series circuit per
 * group. Like the original Power Grid winding owner, two external ports span all turns.
 * No resident block entities or copied fields; every segment retains its own solved RL branch.
 * Groups are deliberately independent of cable connections and chunk residency. */
final class NativeGeneratorTopology {
    private NativeGeneratorTopology(){}
    private record Section(EmbeddedPermanentGrid.Device device,Direction.Axis magnetic,Direction.Axis series,Set<Direction> faces){}
    record Group(List<EmbeddedPermanentGrid.Device> windings){
        Group{windings=List.copyOf(windings);if(windings.isEmpty())throw new IllegalArgumentException("empty winding group");}
        EmbeddedPermanentGrid.Terminal end(int port){var d=port==0?windings.get(0):windings.get(windings.size()-1);return new EmbeddedPermanentGrid.Terminal(d.id(),port);}
    }
    private static final Comparator<EmbeddedPermanentGrid.Device> ORDER=Comparator.comparingLong(EmbeddedPermanentGrid.Device::position).thenComparing(EmbeddedPermanentGrid.Device::id);
    private static Section section(EmbeddedPermanentGrid.Device d){
        var n=d.state().getCompound("IEDGenerator");
        if(d.type().equals(EmbeddedGeneratorDevices.HOUSING)){
            var a=Direction.byName(n.getString("side0"));var b=Direction.byName(n.getString("side1"));
            if(a==null||b==null||a==b||a.getAxis()==b.getAxis())throw new IllegalArgumentException("invalid housing ports");
            return new Section(d,null,null,Set.of(a,b));
        }
        if(!d.type().equals(EmbeddedGeneratorDevices.WINDING)||!n.contains("seriesAxis"))return null;
        var axis=Direction.Axis.byName(n.getString("seriesAxis"));var magnetic=Direction.Axis.byName(n.getString("magneticAxis"));
        if(axis==null||magnetic==null||axis==magnetic)throw new IllegalArgumentException("invalid winding axes");
        var faces=EnumSet.noneOf(Direction.class);for(var dir:Direction.values())if(dir.getAxis()!=magnetic)faces.add(dir);
        return new Section(d,magnetic,axis,faces);
    }
    private static boolean compatible(Section a,Section b,Direction d){
        if(!a.faces().contains(d)||!b.faces().contains(d.getOpposite()))return false;
        // Same winding orientation is required for straight/lateral joins.
        // A housing is the explicit adapter between unlike orientations.
        return a.magnetic()==null||b.magnetic()==null||
            a.magnetic()==b.magnetic()&&a.series()==b.series();
    }
    static Map<UUID,Group> groups(Collection<EmbeddedPermanentGrid.Device> devices){
        var byPos=new HashMap<Long,Section>();var ordered=new ArrayList<Section>();
        for(var d:devices){var q=section(d);if(q==null)continue;if(byPos.putIfAbsent(d.position(),q)!=null)throw new IllegalArgumentException("duplicate excitation position");ordered.add(q);}
        ordered.sort(Comparator.comparing(Section::device,ORDER));
        var visited=new HashSet<UUID>();var result=new LinkedHashMap<UUID,Group>();
        for(var start:ordered){
            if(!visited.add(start.device().id()))continue;
            var todo=new ArrayDeque<Section>();todo.add(start);var members=new ArrayList<EmbeddedPermanentGrid.Device>();var all=new ArrayList<UUID>();
            while(!todo.isEmpty()){
                var a=todo.remove();all.add(a.device().id());if(a.magnetic()!=null)members.add(a.device());
                for(var dir:Direction.values()){
                    var b=byPos.get(BlockPos.of(a.device().position()).relative(dir).asLong());
                    if(b!=null&&compatible(a,b,dir)&&visited.add(b.device().id()))todo.add(b);
                }
            }
            if(members.isEmpty())continue;members.sort(ORDER);var g=new Group(members);for(var id:all)result.put(id,g);
        }
        return Collections.unmodifiableMap(result);
    }
    static List<NativeEarthTopology.Contact> contacts(Collection<EmbeddedPermanentGrid.Device> devices){
        var groups=groups(devices);var out=new ArrayList<NativeEarthTopology.Contact>();
        for(var g:new LinkedHashSet<>(groups.values()))for(int i=1;i<g.windings().size();i++){
            var a=g.windings().get(i-1);var b=g.windings().get(i);
            out.add(new NativeEarthTopology.Contact(new EmbeddedPermanentGrid.Terminal(a.id(),1),new EmbeddedPermanentGrid.Terminal(b.id(),0)));
        }
        var byPosition=new HashMap<Long,EmbeddedPermanentGrid.Device>();for(var d:devices)if(!d.type().equals(NativeCableJunction.TYPE))byPosition.put(d.position(),d);
        for(var d:devices.stream().sorted(ORDER).toList())if(d.type().equals(EmbeddedGeneratorDevices.CONNECTOR)){
            var n=d.state().getCompound("IEDGenerator");if(!n.contains("target",4))continue;
            var target=byPosition.get(n.getLong("target"));int port=n.getInt("port");
            if(target==null||!EmbeddedGeneratorDevices.supports(target.type())||target.type().equals(EmbeddedGeneratorDevices.CONNECTOR)||port<0||port>=EmbeddedPersistentGridDevice.terminals(target.type()))continue;
            var targetPos=BlockPos.of(target.position());var pos=BlockPos.of(d.position());
            int manhattan=Math.abs(targetPos.getX()-pos.getX())+Math.abs(targetPos.getY()-pos.getY())+Math.abs(targetPos.getZ()-pos.getZ());
            if(n.getBoolean("industrialRemote")){
                var targetState=target.state().getCompound("IEDGenerator");
                var axis=Direction.Axis.byName(targetState.getString("industrialAxis"));
                if(!target.type().equals(EmbeddedGeneratorDevices.AC_STAR)
                        ||!targetState.getBoolean("industrial")||axis==null
                        ||!GeneratorElectricalBlock.IndustrialTerminal.position(targetPos,axis,port).equals(pos))
                    continue;
            }else if(manhattan!=1)continue;
            var group=groups.get(target.id());
            if(target.type().equals(EmbeddedGeneratorDevices.HOUSING)&&group==null)continue;
            var end=group==null?new EmbeddedPermanentGrid.Terminal(target.id(),port):group.end(port);
            out.add(new NativeEarthTopology.Contact(new EmbeddedPermanentGrid.Terminal(d.id(),1),end));
        }
        return List.copyOf(out);
    }
}
