package io.github.jvfl2006.industrialelectrodynamics;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

public final class TransformerBlock extends HorizontalElectricBlock implements IBE<TransformerEntity> {
    final boolean modular;
    public TransformerBlock(Properties p,boolean modular){super(p);this.modular=modular;}
    public void initializeTerminals(){
        var p1=new TerminalBoundingBox(Component.literal("P1 / dot"),2,11,2,6,16,6).withColor(0xffb87343);
        var p2=new TerminalBoundingBox(Component.literal("P2"),2,11,10,6,16,14).withColor(0xffb87343);
        var s1=new TerminalBoundingBox(Component.literal("S1 / dot"),10,11,2,14,16,6).withColor(0xffddb15e);
        var s2=new TerminalBoundingBox(Component.literal("S2"),10,11,10,14,16,14).withColor(0xffddb15e);
        setTerminalCollection(horizontalNorthTerminals(this,new TerminalBoundingBox[]{p1,p2,s1,s2},Shapes.or(box(0,0,0,16,11,16),box(2,11,2,6,16,6),box(2,11,10,6,16,14),box(10,11,2,14,16,6),box(10,11,10,14,16,14))));
    }
    @Override public Class<TransformerEntity> getBlockEntityClass(){return TransformerEntity.class;}
    @Override public BlockEntityType<? extends TransformerEntity> getBlockEntityType(){return LabRegistry.TRANSFORMER_ENTITY.get();}
    @Override public InteractionResult use(BlockState state,Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
        if(!player.getItemInHand(hand).isEmpty())return InteractionResult.PASS;
        if(!level.isClientSide&&player instanceof ServerPlayer sp)LabNetwork.open(sp,pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
