package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import static io.github.jvfl2006.industrialelectrodynamics.HvdcModuleBlock.Role;
/** Explicit physical assembly, mirrored by controller orientation. No chunk loading.
 * Two rows of three valve arms, separate capacitor racks and cooling aisle. */
final class HvdcStructure {
    record Slot(int x,int y,int z,Role role){}
    static List<Slot> slots(HvdcRating r){
        var out=new ArrayList<Slot>();
        for(int row=0;row<2;row++)for(int arm=0;arm<3;arm++)for(int y=0;y<r.tiers;y++)
            out.add(new Slot(2+2*arm,y,2+2*row,Role.VALVE));
        for(int row=0;row<3;row++)for(int y=0;y<r.tiers;y++)out.add(new Slot(8,y,2+row,Role.CAPACITOR));
        for(int j=0;j<r.coolers;j++)out.add(new Slot(1+j,0,6,Role.COOLER));
        out.add(new Slot(2,0,0,Role.AC_BAY));out.add(new Slot(6,0,0,Role.DC_BAY));
        out.add(new Slot(3,0,0,Role.FILTER));out.add(new Slot(7,0,0,Role.REACTOR));
        for(int j=0;j<3;j++)out.add(new Slot(2+2*j,0,1,Role.TRANSFORMER));
        return List.copyOf(out);
    }
    static BlockPos position(BlockPos p,Direction f,Slot s){return p.relative(f.getClockWise(),s.x()).relative(f.getOpposite(),s.z()).above(s.y());}
    static PersistentGridFootprint scan(ServerLevel level,BlockPos master,HvdcRating r){
        var state=NativeLoadedWorld.state(level,master);
        if(state==null||!(state.getBlock() instanceof NativeHvdcBlock b)||b.rating!=r)return null;
        var f=state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        var cells=new ArrayList<PersistentGridFootprint.Cell>();
        cells.add(PersistentGridFootprint.Cell.expected(master,b,f,-1,-1));
        for(var slot:slots(r)){var p=position(master,f,slot);var expected=LabRegistry.HVDC_MODULES.get(slot.role()).get();var actual=NativeLoadedWorld.state(level,p);
            if(actual==null||!actual.is(expected))return null;
            cells.add(PersistentGridFootprint.Cell.expected(p,expected,null,-1,-1));
        }
        return new PersistentGridFootprint(cells);
    }
}
