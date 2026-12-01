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
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

final class ProtectionBlock extends HorizontalElectricBlock implements IBE<ProtectionEntity>{
    static final BooleanProperty TRIPPED=BooleanProperty.create("tripped");
    final ProtectionKind kind;
    ProtectionBlock(Properties p,ProtectionKind k){
        super(p);kind=k;registerDefaultState(defaultBlockState().setValue(TRIPPED,false).setValue(GridBlock.MOTION,0));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(TRIPPED,GridBlock.MOTION);}
    void initializeTerminals(){
        var terminals=new TerminalBoundingBox[kind.terminals()];var shape=box(0,0,0,16,12,16);
        int[] colors={0xbd6650,0xd7b958,0x6f96c3,0x999a8c};
        for(int j=0;j<terminals.length;j++){
            int pole=kind.surge()?j:j%kind.poles;
            int x=kind.surge()?4+8*j:kind.x(pole),z=kind.surge()?8:j<kind.poles?3:13;
            String label=kind.surge()?(j==0?"SURGE A":"SURGE B"):(j<kind.poles?"LINE ":"LOAD ")+(kind.poles==2?(pole==0?"L / A":"N / B"):pole==3?"N":String.valueOf((char)('A'+pole)));
            terminals[j]=new TerminalBoundingBox(Component.literal(label),x-1.5,12,z-1.5,x+1.5,16,z+1.5).withColor(colors[kind.poles==2&&pole==1?3:pole]);
            shape=Shapes.or(shape,box(x-1.5,12,z-1.5,x+1.5,16,z+1.5));
        }
        setTerminalCollection(horizontalNorthTerminals(this,terminals,shape));
    }
    @Override public boolean accepts(ItemStack s){return super.accepts(s)||LabRegistry.isIndustrialWire(s);}
    @Override public Class<ProtectionEntity> getBlockEntityClass(){return ProtectionEntity.class;}
    @Override public BlockEntityType<? extends ProtectionEntity> getBlockEntityType(){return LabRegistry.PROTECTION_ENTITY.get();}
    @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player pl,InteractionHand h,BlockHitResult hit){
        if(!pl.getItemInHand(h).isEmpty())return InteractionResult.PASS;
        if(!l.isClientSide&&pl instanceof ServerPlayer sp)LabNetwork.open(sp,p);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}
