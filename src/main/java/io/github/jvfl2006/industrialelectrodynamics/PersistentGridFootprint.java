package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** A verified master/section footprint; never requests a chunk or retains a block entity. */
final class PersistentGridFootprint {
    enum Status { COMPLETE, UNLOADED, BROKEN }
    // Predicate marker, not a registered block. Used only for nonmagnetic
    // neighbours of a supervisor; they are not owned construction pieces.
    private static final String SUPERVISOR_BOUNDARY="ied:supervisor_clear_boundary";
    private static final String SUPERVISOR_MOUNT_BOUNDARY="ied:supervisor_unmounted_boundary";
    private static final String SUPERVISOR_SHELL_BOUNDARY="ied:supervisor_shell_boundary";
    private static final String SUPERVISOR_EXTENSION_BOUNDARY="ied:supervisor_extension_boundary";
    static final int MAX_CELLS=2048;
    record Cell(long pos,String block,String facing,int index,int large){
        Cell {
            if(block.isBlank()||index < -1||large < -1||large>1||
                block.equals(SUPERVISOR_BOUNDARY)&&(!facing.isEmpty()||index!=-1||large!=-1)||
                (block.equals(SUPERVISOR_MOUNT_BOUNDARY)||block.equals(SUPERVISOR_SHELL_BOUNDARY))&&(!facing.isEmpty()||index<1||index>63||large!=-1)||
                block.equals(SUPERVISOR_EXTENSION_BOUNDARY)&&(!facing.isEmpty()||index<0||index>4095||large<0))throw new IllegalArgumentException("invalid footprint cell");
        }
        static Cell expected(BlockPos p,Block block,Direction facing,int index,int large){
            return new Cell(p.asLong(),BuiltInRegistries.BLOCK.getKey(block).toString(),facing==null?"":facing.getName(),index,large);
        }
        static Cell supervisorBoundary(BlockPos p){return new Cell(p.asLong(),SUPERVISOR_BOUNDARY,"",-1,-1);}
        static Cell supervisorMountBoundary(BlockPos p,int directions){return new Cell(p.asLong(),SUPERVISOR_MOUNT_BOUNDARY,"",directions,-1);}
        static Cell supervisorShellBoundary(BlockPos p,int directions){return new Cell(p.asLong(),SUPERVISOR_SHELL_BOUNDARY,"",directions,-1);}
        static Cell supervisorExtensionBoundary(BlockPos p,int mounts,int extensions,boolean magnetic){return new Cell(p.asLong(),SUPERVISOR_EXTENSION_BOUNDARY,"",mounts|(extensions<<6),magnetic?1:0);}
        boolean boundary(){return block.equals(SUPERVISOR_BOUNDARY)||block.equals(SUPERVISOR_MOUNT_BOUNDARY)||block.equals(SUPERVISOR_SHELL_BOUNDARY)||block.equals(SUPERVISOR_EXTENSION_BOUNDARY);}
        boolean matches(BlockState s){
            if(block.equals(SUPERVISOR_EXTENSION_BOUNDARY)){
                if(large==1&&IndustrialPartBlock.magnetic(s))return false;
                if(s.is(LabRegistry.PARTS.get("uhv_winding_extension").get()))return ((index>>6)&(1<<s.getValue(UhvCorePackBlock.FACING).ordinal()))==0;
                return !s.is(LabRegistry.PARTS.get("uhv_core_pack").get())||(index&(1<<s.getValue(UhvCorePackBlock.FACING).ordinal()))==0;
            }
            if(block.equals(SUPERVISOR_MOUNT_BOUNDARY)||block.equals(SUPERVISOR_SHELL_BOUNDARY)){
                if(block.equals(SUPERVISOR_MOUNT_BOUNDARY)&&IndustrialPartBlock.magnetic(s))return false;
                return !s.is(LabRegistry.PARTS.get("uhv_core_pack").get())||(index&(1<<s.getValue(UhvCorePackBlock.FACING).ordinal()))==0;
            }
            if(boundary())return !IndustrialPartBlock.magnetic(s)&&!s.is(LabRegistry.PARTS.get("uhv_core_pack").get());
            if(!BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString().equals(block))return false;
            if(!facing.isEmpty()){
                Direction actual=s.hasProperty(BlockStateProperties.HORIZONTAL_FACING)?s.getValue(BlockStateProperties.HORIZONTAL_FACING):
                    s.hasProperty(BlockStateProperties.FACING)?s.getValue(BlockStateProperties.FACING):null;
                if(actual==null||!actual.getName().equals(facing))return false;
            }
            if(large>=0){
                boolean isLarge=s.hasProperty(LargeEquipmentAssembly.LARGE)&&s.getValue(LargeEquipmentAssembly.LARGE)||s.hasProperty(CabinetAssembly.LARGE)&&s.getValue(CabinetAssembly.LARGE);
                if(isLarge!=(large==1))return false;
            }
            if(index>=0){
                int actual=-1;
                if(s.getBlock() instanceof IedLargeEquipmentSection part)actual=s.getValue(part.cellProperty());
                else if(s.getBlock() instanceof IndustrialCabinetSection)actual=s.getValue(IndustrialCabinetSection.CELL);
                else if(s.getBlock() instanceof ConverterCabinetPart)actual=s.getValue(ConverterCabinetPart.CELL);
                if(actual!=index)return false;
            }
            return true;
        }
    }
    private final List<Cell> cells;
    private final Map<Long,Cell> byPosition;
    PersistentGridFootprint(List<Cell> cells){
        if(cells.isEmpty()||cells.size()>MAX_CELLS||cells.get(0).boundary())throw new IllegalArgumentException("invalid footprint");
        this.cells=List.copyOf(cells);
        byPosition=new HashMap<>();
        for(Cell cell:this.cells){
            if(byPosition.put(cell.pos(),cell)!=null)throw new IllegalArgumentException("duplicate footprint cell");
        }
    }
    boolean hasExtensionBoundary(){return cells.stream().anyMatch(c->c.block().equals(SUPERVISOR_EXTENSION_BOUNDARY));}
    List<Cell> cells(){return cells;}
    long master(){return cells.get(0).pos();}
    PersistentGridFootprint masterOnly(){return new PersistentGridFootprint(List.of(cells.get(0)));}
    // Boundary predicates are verification observations, not owned blocks.
    // An adjacent independent device may occupy a nonmagnetic observation cell.
    boolean overlaps(PersistentGridFootprint other){return cells.stream().anyMatch(c->!c.boundary()&&other.contains(c.pos()));}
    boolean contains(long pos){var cell=byPosition.get(pos);return cell!=null&&!cell.boundary();}
    boolean matchesCell(long pos,BlockState state){var cell=byPosition.get(pos);return cell!=null&&!cell.boundary()&&cell.matches(state);}
    static PersistentGridFootprint of(IedDeviceBlockEntity e){
        var dynamic=e.nativeDynamicFootprint();if(dynamic!=null)return dynamic;
        var s=e.getBlockState();var p=e.getBlockPos();
        Direction facing=s.hasProperty(BlockStateProperties.HORIZONTAL_FACING)?s.getValue(BlockStateProperties.HORIZONTAL_FACING):null;
        var large=LargeEquipmentAssembly.layout(s);var cabinet=CabinetAssembly.layout(s);
        var cells=new ArrayList<Cell>();boolean hasLarge=s.hasProperty(LargeEquipmentAssembly.LARGE)||s.hasProperty(CabinetAssembly.LARGE);
        cells.add(Cell.expected(p,s.getBlock(),facing,-1,hasLarge?(large!=null||cabinet!=null?1:0):-1));
        if(large!=null){
            var part=LabRegistry.LARGE_SECTIONS.get(large);
            if(large.cells()>1&&part==null)throw new IllegalArgumentException("unknown large equipment");
            for(int i=1;i<large.cells();i++)cells.add(Cell.expected(large.cell(p,facing,i),part.get(),facing,i,-1));
        }else if(cabinet!=null){
            var part=LabRegistry.CABINET_SECTIONS.get(cabinet);
            if(cabinet.cells()>1&&part==null)throw new IllegalArgumentException("unknown cabinet");
            for(int i=1;i<cabinet.cells();i++)cells.add(Cell.expected(CabinetAssembly.cell(p,facing,cabinet,i),part.get(),facing,i,-1));
        }else{
            // Both registrations share their original registry object and section geometry.
            for(var kind:ConverterKind.values()){
                if(!s.is(LabRegistry.CONVERTERS.get(kind).get()))continue;
                for(int i=1;i<kind.cells();i++)cells.add(Cell.expected(NativeConverterBlock.cell(p,facing,kind.width,i),LabRegistry.CONVERTER_PARTS.get(kind).get(),facing,i,-1));
                break;
            }
        }
        return new PersistentGridFootprint(cells);
    }
    Status verify(Level level){
        boolean missing=false;
        // Scoped to this synchronous call: one resident chunk lookup per
        // chunk, while every cell is still checked before a solve.
        var chunks=new HashMap<Long,net.minecraft.world.level.chunk.LevelChunk>();
        for(var c:cells){
            var p=BlockPos.of(c.pos());
            BlockState state;
            if(level instanceof net.minecraft.server.level.ServerLevel server){
                long key=net.minecraft.world.level.ChunkPos.asLong(p.getX()>>4,p.getZ()>>4);
                if(!chunks.containsKey(key))chunks.put(key,NativeLoadedWorld.chunk(server,p));
                var chunk=chunks.get(key);state=chunk==null?null:chunk.getBlockState(p);
            }else state=NativeLoadedWorld.state(level,p);
            if(state==null){missing=true;continue;}
            if(!c.matches(state))return Status.BROKEN;
        }
        return missing?Status.UNLOADED:Status.COMPLETE;
    }
    ListTag write(){
        var list=new ListTag();
        for(var c:cells){var t=new CompoundTag();t.putLong("Pos",c.pos());t.putString("Block",c.block());t.putString("Facing",c.facing());t.putInt("Index",c.index());t.putInt("Large",c.large());list.add(t);}
        return list;
    }
    static PersistentGridFootprint read(CompoundTag tag){
        var list=tag.getList("IEDFootprint",Tag.TAG_COMPOUND);var cells=new ArrayList<Cell>();
        for(var item:list){
            var t=(CompoundTag)item;
            if(!t.contains("Pos",Tag.TAG_LONG)||!t.contains("Block",Tag.TAG_STRING)||!t.contains("Index",Tag.TAG_INT)||!t.contains("Large",Tag.TAG_INT))throw new IllegalArgumentException("invalid footprint payload");
            cells.add(new Cell(t.getLong("Pos"),t.getString("Block"),t.getString("Facing"),t.getInt("Index"),t.getInt("Large")));
        }
        return new PersistentGridFootprint(cells);
    }
    @Override public boolean equals(Object other){return other instanceof PersistentGridFootprint f&&cells.equals(f.cells);}
    @Override public int hashCode(){return cells.hashCode();}
}
