package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Shared bounded cabinet occupancy. Old states keep their original model and terminals. */
final class CabinetAssembly {
    static final BooleanProperty LARGE=BooleanProperty.create("large");
    private CabinetAssembly(){}
    static BlockPos cell(BlockPos master,Direction front,CabinetLayout k,int i){return master.relative(front.getClockWise(),k.x(i)).relative(front.getOpposite(),k.z(i)).above(k.y(i));}
    static BlockPos master(BlockPos p,Direction front,CabinetLayout k,int i){return p.relative(front.getCounterClockWise(),k.x(i)).relative(front,k.z(i)).below(k.y(i));}
    static CabinetLayout layout(BlockState s){
        if(!s.hasProperty(LARGE)||!s.getValue(LARGE))return null;
        if(s.getBlock() instanceof NativePhaseBlock b)return CabinetLayout.of(b.kind);
        if(s.getBlock() instanceof NativeProtectionBlock b)return CabinetLayout.of(b.kind);
        if(s.getBlock() instanceof NativeConverterBlock b)return CabinetLayout.of(b.kind);
        if(s.getBlock() instanceof PhaseBlock b)return CabinetLayout.of(b.kind);
        if(s.getBlock() instanceof ProtectionBlock b)return CabinetLayout.of(b.kind);
        if(s.getBlock() instanceof ConverterBlock b)return CabinetLayout.of(b.kind);
        return null;
    }
    static boolean owns(BlockState s,CabinetLayout k,Direction front,int i){
        return s.is(LabRegistry.CABINET_SECTIONS.get(k).get())&&s.getValue(IndustrialCabinetSection.FACING)==front&&s.getValue(IndustrialCabinetSection.CELL)==i;
    }
    static BlockState placement(BlockPlaceContext c,BlockState s,CabinetLayout k){
        if(s==null||k==null)return s;
        var l=c.getLevel();var front=s.getValue(BlockStateProperties.HORIZONTAL_FACING);var p=c.getClickedPos();
        for(int i=1;i<k.cells();i++){
            var q=cell(p,front,k,i);
            if(l.isOutsideBuildHeight(q)||!l.getWorldBorder().isWithinBounds(q)||!l.hasChunkAt(q)||!l.isEmptyBlock(q))return null;
        }
        return s.setValue(LARGE,true);
    }
    static void place(Level l,BlockPos p,BlockState s){
        var k=layout(s);if(k==null||l.isClientSide)return;var f=s.getValue(BlockStateProperties.HORIZONTAL_FACING);
        for(int i=1;i<k.cells();i++){
            var q=cell(p,f,k,i);
            if(!l.isEmptyBlock(q)||!l.setBlock(q,LabRegistry.CABINET_SECTIONS.get(k).get().defaultBlockState().setValue(IndustrialCabinetSection.FACING,f).setValue(IndustrialCabinetSection.CELL,i),3)){
                l.destroyBlock(p,true);return;
            }
        }
    }
    static void remove(Level l,BlockPos p,BlockState s,BlockState next){
        var k=layout(s);if(k==null||l.isClientSide||s.is(next.getBlock()))return;var f=s.getValue(BlockStateProperties.HORIZONTAL_FACING);
        for(int i=1;i<k.cells();i++){var q=cell(p,f,k,i);if(l.hasChunkAt(q)&&owns(l.getBlockState(q),k,f,i))l.removeBlock(q,false);}
    }
    static boolean complete(Level l,BlockPos p,BlockState s){
        var k=layout(s);if(k==null)return true;var f=s.getValue(BlockStateProperties.HORIZONTAL_FACING);
        for(int i=1;i<k.cells();i++){var q=cell(p,f,k,i);if(!l.hasChunkAt(q)||!owns(l.getBlockState(q),k,f,i))return false;}return true;
    }
}
