package io.github.jvfl2006.industrialelectrodynamics;

import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;

final class ProtectionBlock extends IedHorizontalElectricBlock implements IBE<IedDeviceBlockEntity>{
    static final BooleanProperty TRIPPED=EquipmentMotionProperties.TRIPPED;
    final ProtectionKind kind;
    ProtectionBlock(Properties p,ProtectionKind k){
        super(p);kind=k;registerDefaultState(defaultBlockState().setValue(TRIPPED,false).setValue(GridBlock.MOTION,0).setValue(CabinetAssembly.LARGE,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(TRIPPED,GridBlock.MOTION,CabinetAssembly.LARGE);}
    void initializeTerminals(){CabinetGeometry.initialize(this,kind);}
       @Override public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext c){return CabinetAssembly.placement(c,super.getStateForPlacement(c),CabinetLayout.of(kind) /* Protection */);}
    @Override public void setPlacedBy(Level l,BlockPos p,BlockState s,net.minecraft.world.entity.LivingEntity placer,ItemStack stack){super.setPlacedBy(l,p,s,placer,stack);CabinetAssembly.place(l,p,s);}
    @Override public void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moving){CabinetAssembly.remove(l,p,s,next);super.onRemove(s,l,p,next,moving);}
    @Override public net.minecraft.world.level.material.PushReaction getPistonPushReaction(BlockState s){return s.getValue(CabinetAssembly.LARGE)?net.minecraft.world.level.material.PushReaction.BLOCK:super.getPistonPushReaction(s);}
    @Override public InteractionResult onWrenched(BlockState s,net.minecraft.world.item.context.UseOnContext c){return s.getValue(CabinetAssembly.LARGE)?InteractionResult.FAIL:super.onWrenched(s,c);}
 @Override public boolean accepts(ItemStack s){return super.accepts(s)||LabRegistry.isIndustrialWire(s);}
    @Override public Class<IedDeviceBlockEntity> getBlockEntityClass(){return IedDeviceBlockEntity.class;}
    @Override public BlockEntityType<? extends IedDeviceBlockEntity> getBlockEntityType(){return LabRegistry.PROTECTION_ENTITY.get();}
    @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player pl,InteractionHand h,BlockHitResult hit){
        if(!pl.getItemInHand(h).isEmpty())return InteractionResult.PASS;
        if(!l.isClientSide&&pl instanceof ServerPlayer sp)LabNetwork.open(sp,p);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}
