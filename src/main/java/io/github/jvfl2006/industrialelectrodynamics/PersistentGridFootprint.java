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
    record Cell(long pos,String block,String facing,int index,int large){
        Cell {
            if(block.isBlank()||index < -1||large < -1||large>1)throw new IllegalArgumentException("invalid footprint cell");
        }
        static Cell expected(BlockPos p,Block block,Direction facing,int index,int large){
            return new Cell(p.asLong(),BuiltInRegistries.BLOCK.getKey(block).toString(),facing==null?"":facing.getName(),index,large);
        }
        boolean matches(BlockState s){
            if(!BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString().equals(block))return false;
            if(!facing.isEmpty()&&(!s.hasProperty(BlockStateProperties.HORIZONTAL_FACING)||!s.getValue(BlockStateProperties.HORIZONTAL_FACING).getName().equals(facing)))return false;
            if(large>=0){
                boolean isLarge=s.hasProperty(LargeEquipmentAssembly.LARGE)&&s.getValue(LargeEquipmentAssembly.LARGE)||s.hasProperty(CabinetAssembly.LARGE)&&s.getValue(CabinetAssembly.LARGE);
                if(isLarge!=(large==1))return false;
            }
            if(index>=0){
                int actual=-1;
                if(s.getBlock() instanceof LargeEquipmentSection part)actual=s.getValue(part.cellProperty());
                else if(s.getBlock() instanceof IndustrialCabinetSection)actual=s.getValue(IndustrialCabinetSection.CELL);
                else if(s.getBlock() instanceof ConverterCabinetPart)actual=s.getValue(ConverterCabinetPart.CELL);
                if(actual!=index)return false;
            }
            return true;
        }
    }
    private final List<Cell> cells;
    PersistentGridFootprint(List<Cell> cells){
        if(cells.isEmpty()||cells.size()>2048||cells.stream().map(Cell::pos).distinct().count()!=cells.size())throw new IllegalArgumentException("invalid footprint");
        this.cells=List.copyOf(cells);
    }
    long master(){return cells.get(0).pos();}
    boolean contains(long pos){return cells.stream().anyMatch(c->c.pos()==pos);}
    boolean matchesCell(long pos,BlockState state){return cells.stream().anyMatch(c->c.pos()==pos&&c.matches(state));}
    static PersistentGridFootprint of(IedElectricBlockEntity e){
        if(e instanceof TeslaEntity t&&t.persistentLayout()!=null){
            var layout=t.persistentLayout();var cells=new ArrayList<Cell>();
            cells.add(Cell.expected(t.getBlockPos(),t.getBlockState().getBlock(),t.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING),-1,-1));
            cells.add(Cell.expected(layout.center(),LabRegistry.TESLA_MODULES.get(TeslaModuleBlock.Role.BASE).get(),null,-1,-1));
            for(var pos:layout.primary())cells.add(Cell.expected(pos,LabRegistry.TESLA_MODULES.get(TeslaModuleBlock.Role.PRIMARY).get(),null,-1,-1));
            for(int i=1;i<=layout.secondary();i++)cells.add(Cell.expected(layout.center().above(i),LabRegistry.TESLA_MODULES.get(TeslaModuleBlock.Role.SECONDARY).get(),null,-1,-1));
            cells.add(Cell.expected(layout.top(),LabRegistry.TESLA_MODULES.get(TeslaModuleBlock.Role.TOP).get(),null,-1,-1));
            return new PersistentGridFootprint(cells);
        }
        if(e instanceof TransformerEntity t&&t.modular()&&t.coreFootprint()!=null)return t.coreFootprint();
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
        }else if(s.getBlock() instanceof ConverterBlock block){
            for(int i=1;i<block.kind.cells();i++)cells.add(Cell.expected(ConverterBlock.cell(p,facing,block.kind.width,i),LabRegistry.CONVERTER_PARTS.get(block.kind).get(),facing,i,-1));
        }
        return new PersistentGridFootprint(cells);
    }
    Status verify(Level level){
        boolean missing=false;
        for(var c:cells){
            var p=BlockPos.of(c.pos());
            if(!level.hasChunkAt(p)){missing=true;continue;}
            if(!c.matches(level.getBlockState(p)))return Status.BROKEN;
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
