package io.github.jvfl2006.industrialelectrodynamics;

import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

final class ConverterBlock extends HorizontalElectricBlock implements IBE<ConverterEntity> {
    static final IntegerProperty FAN=IntegerProperty.create("fan",0,3);
    static final BooleanProperty FAULT=BooleanProperty.create("fault");
    final ConverterKind kind;
    ConverterBlock(Properties p,ConverterKind k){
        super(p);kind=k;registerDefaultState(defaultBlockState().setValue(FAN,0).setValue(FAULT,false).setValue(CabinetAssembly.LARGE,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
        super.createBlockStateDefinition(b);b.add(FAN,FAULT,CabinetAssembly.LARGE);
    }
    void initializeTerminals(){
        var t=new TerminalBoundingBox[kind.terminals()];
        var shape=box(0,0,3,16,16,16);
        int[] colors={0xbd6650,0xd7b958,0x6f96c3,0x999a8c};
        for(int j=0;j<kind.ac;j++){
            int x=kind.ac==4?2+4*j:3+5*j;
            t[j]=new TerminalBoundingBox(Component.literal(kind.ac==2?"AC "+(j+1):j==3?"N":"AC "+(char)('A'+j)),x-1.5,9,0,x+1.5,13,3).withColor(colors[j]);
            shape=Shapes.or(shape,box(x-1.5,9,0,x+1.5,13,3));
        }
        t[kind.ac]=new TerminalBoundingBox(Component.literal("DC +"),3,2,0,7,6,3).withColor(0xc54e43);
        t[kind.ac+1]=new TerminalBoundingBox(Component.literal("DC -"),9,2,0,13,6,3).withColor(0x567eaf);
        shape=Shapes.or(shape,box(3,2,0,7,6,3),box(9,2,0,13,6,3));
        setTerminalCollection(horizontalNorthTerminals(this,t,shape));
    }
    static BlockPos cell(BlockPos base,Direction front,int width,int i){
        return base.relative(front.getClockWise(),i%width).above(i/width);
    }
    boolean owns(BlockState s,Direction facing,int i){
        return s.is(LabRegistry.CONVERTER_PARTS.get(kind).get())&&s.getValue(ConverterCabinetPart.FACING)==facing&&s.getValue(ConverterCabinetPart.CELL)==i;
    }
    boolean complete(Level l,BlockPos base,BlockState s){
        if(s.getValue(CabinetAssembly.LARGE))return CabinetAssembly.complete(l,base,s);
        var facing=s.getValue(HORIZONTAL_FACING);
        for(int i=1;i<kind.cells();i++){
            var q=cell(base,facing,kind.width,i);
            if(!l.hasChunkAt(q)||!owns(l.getBlockState(q),facing,i))return false;
        }return true;
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c){
        var s=super.getStateForPlacement(c);if(s==null)return null;
        if(CabinetLayout.of(kind)!=null)return CabinetAssembly.placement(c,s,CabinetLayout.of(kind));
        var l=c.getLevel();var p=c.getClickedPos();var facing=s.getValue(HORIZONTAL_FACING);
        for(int i=1;i<kind.cells();i++){
            var q=cell(p,facing,kind.width,i);
            if(l.isOutsideBuildHeight(q)||!l.getWorldBorder().isWithinBounds(q)||!l.hasChunkAt(q)||!l.isEmptyBlock(q))return null;
        }return s;
    }
    @Override public void setPlacedBy(Level l,BlockPos p,BlockState s,LivingEntity placer,ItemStack stack){
        super.setPlacedBy(l,p,s,placer,stack);if(l.isClientSide)return;
        if(s.getValue(CabinetAssembly.LARGE)){CabinetAssembly.place(l,p,s);return;}
        var facing=s.getValue(HORIZONTAL_FACING);
        for(int i=1;i<kind.cells();i++){
            var q=cell(p,facing,kind.width,i);
            if(!l.isEmptyBlock(q)){l.destroyBlock(p,true);return;}
            l.setBlock(q,LabRegistry.CONVERTER_PARTS.get(kind).get().defaultBlockState().setValue(ConverterCabinetPart.FACING,facing).setValue(ConverterCabinetPart.CELL,i),3);
        }
    }
    @Override public void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moving){
        if(s.getValue(CabinetAssembly.LARGE)){CabinetAssembly.remove(l,p,s,next);super.onRemove(s,l,p,next,moving);return;}
        if(!s.is(next.getBlock())&&!l.isClientSide){
            var facing=s.getValue(HORIZONTAL_FACING);
            for(int i=1;i<kind.cells();i++){
                var q=cell(p,facing,kind.width,i);
                if(l.hasChunkAt(q)&&owns(l.getBlockState(q),facing,i))l.removeBlock(q,false);
            }
        }
        super.onRemove(s,l,p,next,moving);
    }
    @Override public net.minecraft.world.level.material.PushReaction getPistonPushReaction(BlockState s){return net.minecraft.world.level.material.PushReaction.BLOCK;}
    @Override public InteractionResult onWrenched(BlockState s,net.minecraft.world.item.context.UseOnContext c){return InteractionResult.FAIL;}
    @Override public boolean accepts(ItemStack s){return super.accepts(s)||LabRegistry.isIndustrialWire(s);}
    @Override public Class<ConverterEntity> getBlockEntityClass(){return ConverterEntity.class;}
    @Override public BlockEntityType<? extends ConverterEntity> getBlockEntityType(){return LabRegistry.CONVERTER_ENTITY.get();}
    @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player pl,InteractionHand h,BlockHitResult hit){
        if(!pl.getItemInHand(h).isEmpty())return InteractionResult.PASS;
        if(!l.isClientSide&&pl instanceof ServerPlayer sp)LabNetwork.open(sp,p);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}
