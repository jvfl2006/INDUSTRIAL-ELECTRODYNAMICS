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
        super(p);kind=k;registerDefaultState(defaultBlockState().setValue(TRIPPED,false).setValue(GridBlock.MOTION,0).setValue(CabinetAssembly.LARGE,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(TRIPPED,GridBlock.MOTION,CabinetAssembly.LARGE);}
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
        var large=new TerminalBoundingBox[terminals.length];
        for(int j=0;j<large.length;j++){
            int cols=large.length>4?large.length/2:large.length;
            int column=j%cols,row=j/cols;
            double xx=cols==4?2+4*column:cols==3?3+5*column:4+8*column;
            double yy=row==0?12:5;
            var label=terminals[j].getName();
            large[j]=new TerminalBoundingBox(label,xx-1.5,yy-1.8,0,xx+1.5,yy+1.8,3).withColor(new int[]{0xbd6650,0xd7b958,0x6f96c3,0x999a8c}[column]);
        }
        var legacyShape=net.createmod.catnip.math.VoxelShaper.forHorizontal(shape,net.minecraft.core.Direction.NORTH);
        var largeShape=net.createmod.catnip.math.VoxelShaper.forHorizontal(box(0,0,3,16,16,16),net.minecraft.core.Direction.NORTH);
        setTerminalCollection(org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection.builder(this)
            .forAllStatesExcept(state->org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection.each(state.getValue(CabinetAssembly.LARGE)?large:terminals,terminal->switch(state.getValue(HORIZONTAL_FACING)){
                case NORTH->terminal;case EAST->terminal.rotateAroundY(90);case SOUTH->terminal.rotateAroundY(180);case WEST->terminal.rotateAroundY(-90);default->throw new IllegalStateException();
            }),GridBlock.MOTION,TRIPPED)
            .withShapeMapper(state->(state.getValue(CabinetAssembly.LARGE)?largeShape:legacyShape).get(state.getValue(HORIZONTAL_FACING))).build());
    }
       @Override public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext c){return CabinetAssembly.placement(c,super.getStateForPlacement(c),CabinetLayout.of(kind) /* Protection */);}
    @Override public void setPlacedBy(Level l,BlockPos p,BlockState s,net.minecraft.world.entity.LivingEntity placer,ItemStack stack){super.setPlacedBy(l,p,s,placer,stack);CabinetAssembly.place(l,p,s);}
    @Override public void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moving){CabinetAssembly.remove(l,p,s,next);super.onRemove(s,l,p,next,moving);}
    @Override public net.minecraft.world.level.material.PushReaction getPistonPushReaction(BlockState s){return s.getValue(CabinetAssembly.LARGE)?net.minecraft.world.level.material.PushReaction.BLOCK:super.getPistonPushReaction(s);}
    @Override public InteractionResult onWrenched(BlockState s,net.minecraft.world.item.context.UseOnContext c){return s.getValue(CabinetAssembly.LARGE)?InteractionResult.FAIL:super.onWrenched(s,c);}
 @Override public boolean accepts(ItemStack s){return super.accepts(s)||LabRegistry.isIndustrialWire(s);}
    @Override public Class<ProtectionEntity> getBlockEntityClass(){return ProtectionEntity.class;}
    @Override public BlockEntityType<? extends ProtectionEntity> getBlockEntityType(){return LabRegistry.PROTECTION_ENTITY.get();}
    @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player pl,InteractionHand h,BlockHitResult hit){
        if(!pl.getItemInHand(h).isEmpty())return InteractionResult.PASS;
        if(!l.isClientSide&&pl instanceof ServerPlayer sp)LabNetwork.open(sp,p);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}
