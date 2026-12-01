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
import net.minecraft.world.phys.BlockHitResult;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
public final class PhaseBlock extends HorizontalElectricBlock implements IBE<PhaseEntity>{
 final PhaseKind kind;
 public PhaseBlock(Properties p,PhaseKind kind){super(p);this.kind=kind;registerDefaultState(defaultBlockState().setValue(GridBlock.MOTION,0).setValue(CabinetAssembly.LARGE,false));}
 @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(GridBlock.MOTION,CabinetAssembly.LARGE);}
 void initializeTerminals(){
   var shape=box(0,0,0,16,12,16);
   TerminalBoundingBox[] t=new TerminalBoundingBox[kind.count];int[] color={0xbd6650,0xd7b958,0x6f96c3,0x999a8c};String[] phases={"A","B","C","N"};
   for(int j=0;j<t.length;j++){int x=2+4*(j%4),z=j<4?3:13;
     if(kind.board()){boolean delta=kind==PhaseKind.DELTA;String[] names=delta?new String[]{"A / U1","B / V1","C / W1","U2","V2","W2"}:new String[]{"A / U1","B / V1","C / W1","N","U2","V2","W2"};if(delta){x=2+4*(j%3);z=j<3?3:13;}t[j]=new TerminalBoundingBox(Component.literal(names[j]),x-1.5,12,z-1.5,x+1.5,16,z+1.5).withColor(color[delta?j%3:j%4]);shape=net.minecraft.world.phys.shapes.Shapes.or(shape,box(x-1.5,12,z-1.5,x+1.5,16,z+1.5));continue;}
     t[j]=new TerminalBoundingBox(Component.literal((kind==PhaseKind.SOURCE?"":j<4?"IN ":"OUT ")+phases[j%4]),x-1.5,12,z-1.5,x+1.5,16,z+1.5).withColor(color[j%4]);}
   var large=new TerminalBoundingBox[t.length];
        for(int j=0;j<large.length;j++){
            int cols=Math.min(4,large.length>4?(large.length+1)/2:large.length);
            int column=j%cols,row=j/cols;
            double xx=cols==4?2+4*column:cols==3?3+5*column:4+8*column;
            double yy=row==0?12:5;
            var label=t[j].getName();
            large[j]=new TerminalBoundingBox(label,xx-1.5,yy-1.8,0,xx+1.5,yy+1.8,3).withColor(new int[]{0xbd6650,0xd7b958,0x6f96c3,0x999a8c}[column]);
        }
        var legacyShape=net.createmod.catnip.math.VoxelShaper.forHorizontal(shape,net.minecraft.core.Direction.NORTH);
        var largeShape=net.createmod.catnip.math.VoxelShaper.forHorizontal(box(0,0,3,16,16,16),net.minecraft.core.Direction.NORTH);
        setTerminalCollection(org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection.builder(this)
            .forAllStatesExcept(state->org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection.each(state.getValue(CabinetAssembly.LARGE)?large:t,terminal->switch(state.getValue(HORIZONTAL_FACING)){
                case NORTH->terminal;case EAST->terminal.rotateAroundY(90);case SOUTH->terminal.rotateAroundY(180);case WEST->terminal.rotateAroundY(-90);default->throw new IllegalStateException();
            }),GridBlock.MOTION)
            .withShapeMapper(state->(state.getValue(CabinetAssembly.LARGE)?largeShape:legacyShape).get(state.getValue(HORIZONTAL_FACING))).build());
 }
    @Override public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext c){return CabinetAssembly.placement(c,super.getStateForPlacement(c),CabinetLayout.of(kind));}
    @Override public void setPlacedBy(Level l,BlockPos p,BlockState s,net.minecraft.world.entity.LivingEntity placer,ItemStack stack){super.setPlacedBy(l,p,s,placer,stack);CabinetAssembly.place(l,p,s);}
    @Override public void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moving){CabinetAssembly.remove(l,p,s,next);super.onRemove(s,l,p,next,moving);}
    @Override public net.minecraft.world.level.material.PushReaction getPistonPushReaction(BlockState s){return s.getValue(CabinetAssembly.LARGE)?net.minecraft.world.level.material.PushReaction.BLOCK:super.getPistonPushReaction(s);}
    @Override public InteractionResult onWrenched(BlockState s,net.minecraft.world.item.context.UseOnContext c){return s.getValue(CabinetAssembly.LARGE)?InteractionResult.FAIL:super.onWrenched(s,c);}
 @Override public boolean accepts(ItemStack s){return super.accepts(s)||LabRegistry.isIndustrialWire(s);}
 @Override public Class<PhaseEntity> getBlockEntityClass(){return PhaseEntity.class;}
 @Override public BlockEntityType<? extends PhaseEntity> getBlockEntityType(){return LabRegistry.PHASE_ENTITY.get();}
 @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player pl,InteractionHand h,BlockHitResult hit){
   if(!pl.getItemInHand(h).isEmpty())return InteractionResult.PASS;
   if(!l.isClientSide&&pl instanceof ServerPlayer sp)LabNetwork.open(sp,p);return InteractionResult.sidedSuccess(l.isClientSide);
 }
}
