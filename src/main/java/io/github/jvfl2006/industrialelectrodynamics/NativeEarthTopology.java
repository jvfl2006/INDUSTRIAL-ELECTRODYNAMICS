package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Explicit soil-return scheduling and physical mesh contacts. Soil reference
 * is the existing solver's zero-potential earth, not a zero-ohm bond between
 * terminals. Adjacent mesh metal has its original finite contact resistance. */
final class NativeEarthTopology {
    static final float MESH_CONTACT_OHMS=.00005f;
    record Mesh(UUID id,long position,Direction facing){}
    record Contact(EmbeddedPermanentGrid.Terminal a,EmbeddedPermanentGrid.Terminal b){}
    static boolean participates(String type,CompoundTag state){
        if(type.equals("grid:GROUND"))return true;
        if(!type.equals("source"))return false;
        var c=state.getCompound("IEDSource");
        return !c.contains("EarthReference")||c.getBoolean("EarthReference");
    }
    static Mesh mesh(UUID id,long position,CompoundTag state){
        var cells=state.getList("IEDFootprint",Tag.TAG_COMPOUND);
        if(cells.size()!=1)throw new IllegalArgumentException("mesh requires verified single-block footprint");
        var c=cells.getCompound(0);
        var facing=Direction.byName(c.getString("Facing"));
        if(!c.contains("Pos",Tag.TAG_LONG)||c.getLong("Pos")!=position||facing==null
            ||!facing.getAxis().isHorizontal()||c.getInt("Large")==1)
            throw new IllegalArgumentException("invalid mesh orientation");
        return new Mesh(id,position,facing);
    }
    static int terminal(Direction front,Direction towards){
        var right=front.getClockWise();
        if(towards==right)return 1;if(towards==right.getOpposite())return 0;
        if(towards==front)return 2;if(towards==front.getOpposite())return 3;
        throw new IllegalArgumentException("not a horizontal mesh contact");
    }
    static List<Contact> contacts(Collection<Mesh> meshes){
        var byPos=new TreeMap<Long,Mesh>();
        for(var m:meshes)if(byPos.putIfAbsent(m.position(),m)!=null)throw new IllegalArgumentException("duplicate mesh position");
        var result=new ArrayList<Contact>();
        for(var m:byPos.values())for(var dir:Direction.Plane.HORIZONTAL){
            var next=byPos.get(BlockPos.of(m.position()).relative(dir).asLong());
            if(next==null||m.position()>=next.position())continue;
            result.add(new Contact(new EmbeddedPermanentGrid.Terminal(m.id(),terminal(m.facing(),dir)),
                new EmbeddedPermanentGrid.Terminal(next.id(),terminal(next.facing(),dir.getOpposite()))));
        }
        return List.copyOf(result);
    }
    private record Face(long position,Direction direction){}
    private record BusPort(UUID device,long master,int terminal,BlockPos cell,Direction direction){}
    static List<Contact> busContacts(Collection<EmbeddedPermanentGrid.Device> devices){
        var ports=new ArrayList<BusPort>();var faces=new HashMap<Face,BusPort>();
        for(var d:devices){
            if(!d.type().startsWith("grid:"))continue;var kind=GridKind.valueOf(d.type().substring(5));if(!kind.bus())continue;
            var cells=d.state().getList("IEDFootprint",Tag.TAG_COMPOUND);if(cells.isEmpty())continue;
            var root=cells.getCompound(0);var front=Direction.byName(root.getString("Facing"));
            if(front==null||!front.getAxis().isHorizontal()||root.getLong("Pos")!=d.position())throw new IllegalArgumentException("invalid bus footprint");
            var layout=root.getInt("Large")==1?LargeEquipmentLayout.of(kind):null;
            if(root.getInt("Large")==1&&layout==null)throw new IllegalArgumentException("invalid large bus layout");
            for(var dir:Direction.Plane.HORIZONTAL){
                int i=terminal(front,dir);if(i>=kind.terminals)continue;
                var master=BlockPos.of(d.position());var cell=layout==null?master:layout.cell(master,front,layout.portCell(i));
                var port=new BusPort(d.id(),d.position(),i,cell,dir);if(faces.putIfAbsent(new Face(cell.asLong(),dir),port)!=null)throw new IllegalArgumentException("overlapping bus ports");ports.add(port);
            }
        }
        ports.sort(Comparator.comparingLong(BusPort::master).thenComparingInt(BusPort::terminal));
        var result=new ArrayList<Contact>();
        for(var p:ports){var q=faces.get(new Face(p.cell().relative(p.direction()).asLong(),p.direction().getOpposite()));
            if(q!=null&&p.master()<q.master())result.add(new Contact(new EmbeddedPermanentGrid.Terminal(p.device(),p.terminal()),new EmbeddedPermanentGrid.Terminal(q.device(),q.terminal())));
        }return List.copyOf(result);
    }
    static List<Contact> conductorContacts(Collection<EmbeddedPermanentGrid.Device> devices){
        var byPosition=new HashMap<Long,EmbeddedPermanentGrid.Device>();
        for(var d:devices)if(d.type().startsWith("conductor:"))byPosition.put(d.position(),d);
        var result=new ArrayList<Contact>();var ordered=new ArrayList<>(byPosition.values());ordered.sort(Comparator.comparingLong(EmbeddedPermanentGrid.Device::position));
        for(var a:ordered){
            var axis=Direction.byName(a.state().getCompound("IEDConductor").getString("axis"));if(axis==null)throw new IllegalArgumentException("invalid conductor axis");
            for(var dir:List.of(axis,axis.getOpposite())){
                var b=byPosition.get(BlockPos.of(a.position()).relative(dir).asLong());
                if(b==null||a.position()>=b.position()||a.type().equals("conductor:bushing")&&b.type().equals("conductor:bushing"))continue;
                var other=Direction.byName(b.state().getCompound("IEDConductor").getString("axis"));if(other==null)throw new IllegalArgumentException("invalid conductor axis");
                if(other.getAxis()!=dir.getAxis())continue;
                result.add(new Contact(new EmbeddedPermanentGrid.Terminal(a.id(),dir==axis?1:0),new EmbeddedPermanentGrid.Terminal(b.id(),dir.getOpposite()==other?1:0)));
            }
        }return List.copyOf(result);
    }
    private NativeEarthTopology(){}
}
