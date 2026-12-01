package io.github.jvfl2006.industrialelectrodynamics;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import org.patryk3211.powergrid.electricity.base.ElectricBlock;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;

/** Two real local terminals per coil. Facing determines winding dot and core axis. */
public final class LinkedCoilBlock extends ElectricBlock implements IBE<LinkedCoilEntity>{
 public static final DirectionProperty AXIS_DIRECTION=BlockStateProperties.FACING;
 final boolean secondary;
 public LinkedCoilBlock(Properties p,boolean s){super(p);secondary=s;registerDefaultState(defaultBlockState().setValue(AXIS_DIRECTION,Direction.UP));}
 @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(AXIS_DIRECTION);}
 @Override public BlockState getStateForPlacement(BlockPlaceContext c){return defaultBlockState().setValue(AXIS_DIRECTION,c.getClickedFace());}
 @Override public BlockState rotate(BlockState s,Rotation r){return s.setValue(AXIS_DIRECTION,r.rotate(s.getValue(AXIS_DIRECTION)));}
 static TerminalBoundingBox oriented(TerminalBoundingBox t,Direction dir){return switch(dir){
   case UP->t;case DOWN->t.rotateAroundX(180);case NORTH->t.rotateAroundX(90);case SOUTH->t.rotateAroundX(-90);case EAST->t.rotateAroundZ(90);case WEST->t.rotateAroundZ(-90);
 };}
 void initializeTerminals(){
   var a=new TerminalBoundingBox(Component.literal("1 / DOT"),12,2,5,16,6,9).withColor(0xe4b56d);
   var b=new TerminalBoundingBox(Component.literal("2"),12,10,5,16,14,9).withColor(0xc47948);
   setTerminalCollection(BlockStateTerminalCollection.builder(this)
     .forAllStates(s->new TerminalBoundingBox[]{oriented(a,s.getValue(AXIS_DIRECTION)),oriented(b,s.getValue(AXIS_DIRECTION))})
     .withShapeMapper(s->box(1,0,1,15,16,15)).build());
 }
 @Override public boolean accepts(ItemStack s){return super.accepts(s)||LabRegistry.isIndustrialWire(s);}
 @Override public Class<LinkedCoilEntity> getBlockEntityClass(){return LinkedCoilEntity.class;}
 @Override public BlockEntityType<? extends LinkedCoilEntity> getBlockEntityType(){return LabRegistry.COIL_ENTITY.get();}
 @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player player,InteractionHand h,BlockHitResult hit){
   if(!player.getItemInHand(h).isEmpty())return InteractionResult.PASS;
   if(!l.isClientSide&&player instanceof ServerPlayer sp&&l.getBlockEntity(p) instanceof LinkedCoilEntity e)
     sp.displayClientMessage(Component.literal(e.description()),true);
   return InteractionResult.sidedSuccess(l.isClientSide);
 }
}
