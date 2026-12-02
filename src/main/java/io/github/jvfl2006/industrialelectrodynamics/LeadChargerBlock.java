package io.github.jvfl2006.industrialelectrodynamics;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

final class LeadChargerBlock extends HorizontalElectricBlock implements IBE<LeadChargerEntity> {
    LeadChargerBlock(Properties p){super(p);}
    void initializeTerminals(){
        var a=new TerminalBoundingBox(Component.literal("DC IN +"),2,9,0,6,13,3).withColor(0xc54e43);
        var b=new TerminalBoundingBox(Component.literal("DC IN -"),10,9,0,14,13,3).withColor(0x333333);
        var c=new TerminalBoundingBox(Component.literal("BAT OUT +"),2,2,0,6,6,3).withColor(0xc54e43);
        var d=new TerminalBoundingBox(Component.literal("BAT OUT -"),10,2,0,14,6,3).withColor(0x333333);
        setTerminalCollection(horizontalNorthTerminals(this,new TerminalBoundingBox[]{a,b,c,d},Shapes.or(box(0,0,3,16,16,16),box(2,9,0,6,13,3),box(10,9,0,14,13,3),box(2,2,0,6,6,3),box(10,2,0,14,6,3))));
    }
    @Override public boolean accepts(ItemStack s){return super.accepts(s)||LabRegistry.isIndustrialWire(s);}
    @Override public Class<LeadChargerEntity> getBlockEntityClass(){return LeadChargerEntity.class;}
    @Override public BlockEntityType<? extends LeadChargerEntity> getBlockEntityType(){return LabRegistry.LEAD_CHARGER_ENTITY.get();}
    @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player pl,InteractionHand h,BlockHitResult hit){
        if(!pl.getItemInHand(h).isEmpty())return InteractionResult.PASS;
        if(!l.isClientSide&&pl instanceof ServerPlayer sp)LabNetwork.open(sp,p);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}
