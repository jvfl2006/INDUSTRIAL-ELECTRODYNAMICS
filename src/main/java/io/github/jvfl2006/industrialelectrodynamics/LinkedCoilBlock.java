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
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import org.patryk3211.powergrid.electricity.base.ElectricBlock;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;

/** Two real local terminals per coil. Facing determines winding dot and core axis. */
public final class LinkedCoilBlock extends ElectricBlock implements IBE<LinkedCoilEntity>{
 public static final DirectionProperty AXIS_DIRECTION=BlockStateProperties.FACING;
 public static final IntegerProperty PORT_ROTATION=IntegerProperty.create("port_rotation",0,3);
 private static final int[] DOT={14,1,4,16,7,12}, RETURN={14,9,4,16,15,12}, BODY={1,0,1,15,16,15};
 final boolean secondary;
 public LinkedCoilBlock(Properties p,boolean s){super(p);secondary=s;registerDefaultState(defaultBlockState().setValue(AXIS_DIRECTION,Direction.UP).setValue(PORT_ROTATION,0));}
 @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(AXIS_DIRECTION,PORT_ROTATION);}
 @Override public BlockState getStateForPlacement(BlockPlaceContext c){
   Direction axis=c.getClickedFace(),side=axis.getAxis()==Direction.Axis.Y?c.getHorizontalDirection().getOpposite():Direction.UP;
   return defaultBlockState().setValue(AXIS_DIRECTION,axis).setValue(PORT_ROTATION,PortGeometry.spinFor(axis,side));
 }
 @Override public BlockState rotate(BlockState s,Rotation r){
   Direction axis=s.getValue(AXIS_DIRECTION),side=PortGeometry.side(axis,s.getValue(PORT_ROTATION));
   Direction next=r.rotate(axis);return s.setValue(AXIS_DIRECTION,next).setValue(PORT_ROTATION,PortGeometry.spinFor(next,r.rotate(side)));
 }
 @Override public BlockState mirror(BlockState s,Mirror m){
   Direction axis=s.getValue(AXIS_DIRECTION),side=PortGeometry.side(axis,s.getValue(PORT_ROTATION));
   Direction next=m.mirror(axis);return s.setValue(AXIS_DIRECTION,next).setValue(PORT_ROTATION,PortGeometry.spinFor(next,m.mirror(side)));
 }
 void initializeTerminals(){
   setTerminalCollection(BlockStateTerminalCollection.builder(this)
     .forAllStates(s->{Direction axis=s.getValue(AXIS_DIRECTION);int spin=s.getValue(PORT_ROTATION);
       return new TerminalBoundingBox[]{PortGeometry.terminal("1 / DOT",0xe4b56d,DOT,axis,spin),PortGeometry.terminal("2 / RETURN",0xc47948,RETURN,axis,spin)};})
     .withShapeMapper(s->{Direction axis=s.getValue(AXIS_DIRECTION);int spin=s.getValue(PORT_ROTATION);
       return Shapes.or(PortGeometry.shape(BODY,axis,spin),PortGeometry.shape(DOT,axis,spin),PortGeometry.shape(RETURN,axis,spin));}).build());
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
