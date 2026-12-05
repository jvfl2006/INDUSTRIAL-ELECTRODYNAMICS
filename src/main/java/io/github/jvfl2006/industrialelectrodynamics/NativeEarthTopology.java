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
    private NativeEarthTopology(){}
}
