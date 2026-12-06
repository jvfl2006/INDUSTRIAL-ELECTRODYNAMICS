package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
/** Durable finite contacts, derived from the saved placement geometry, not resident chunks. */
final class NativeGeneratorTopology {
    private NativeGeneratorTopology(){}
    record Face(long position,Direction direction){}
    record Port(EmbeddedPermanentGrid.Terminal terminal,Face face){}
    static List<NativeEarthTopology.Contact> contacts(Collection<EmbeddedPermanentGrid.Device> devices){
        Map<Face,Port> byFace=new HashMap<>();List<Port> ports=new ArrayList<>();
        for(var d:devices){
            var data=d.state().getCompound("IEDGenerator");Direction a,b;
            if(d.type().equals(EmbeddedGeneratorDevices.HOUSING)){
                a=Direction.byName(data.getString("side0"));b=Direction.byName(data.getString("side1"));
                if(a==null||b==null||a==b||a.getAxis()==b.getAxis())throw new IllegalArgumentException("invalid housing ports");
            }else if(d.type().equals(EmbeddedGeneratorDevices.WINDING)&&data.contains("seriesAxis")){
                Direction.Axis axis=Direction.Axis.byName(data.getString("seriesAxis"));
                Direction.Axis magnetic=Direction.Axis.byName(data.getString("magneticAxis"));
                if(axis==null||magnetic==null||axis==magnetic)throw new IllegalArgumentException("invalid winding axes");
                a=Direction.fromAxisAndDirection(axis,Direction.AxisDirection.NEGATIVE);b=a.getOpposite();
            }else continue;
            int index=0;for(var direction:List.of(a,b)){
                var face=new Face(d.position(),direction);var port=new Port(new EmbeddedPermanentGrid.Terminal(d.id(),index++),face);
                if(byFace.putIfAbsent(face,port)!=null)throw new IllegalArgumentException("duplicate generator face");ports.add(port);
            }
        }
        ports.sort(Comparator.comparingLong((Port x)->x.face().position()).thenComparingInt(x->x.terminal().index()));
        var result=new ArrayList<NativeEarthTopology.Contact>();
        for(var port:ports){var f=port.face();var q=byFace.get(new Face(BlockPos.of(f.position()).relative(f.direction()).asLong(),f.direction().getOpposite()));
            if(q!=null&&f.position()<q.face().position())result.add(new NativeEarthTopology.Contact(port.terminal(),q.terminal()));
        }
        var byPosition=new HashMap<Long,EmbeddedPermanentGrid.Device>();
        for(var d:devices)if(!d.type().equals(NativeCableJunction.TYPE))byPosition.put(d.position(),d);
        for(var d:devices)if(d.type().equals(EmbeddedGeneratorDevices.CONNECTOR)){
            var n=d.state().getCompound("IEDGenerator");if(!n.contains("target",4))continue;
            var target=byPosition.get(n.getLong("target"));int port=n.getInt("port");
            if(target!=null&&EmbeddedGeneratorDevices.supports(target.type())&&!target.type().equals(EmbeddedGeneratorDevices.CONNECTOR)&&!target.type().equals(EmbeddedGeneratorDevices.HOUSING)&&port>=0&&port<EmbeddedGeneratorDevices.terminals(target.type()))
                result.add(new NativeEarthTopology.Contact(new EmbeddedPermanentGrid.Terminal(d.id(),1),new EmbeddedPermanentGrid.Terminal(target.id(),port)));
        }
        return List.copyOf(result);
    }
}
