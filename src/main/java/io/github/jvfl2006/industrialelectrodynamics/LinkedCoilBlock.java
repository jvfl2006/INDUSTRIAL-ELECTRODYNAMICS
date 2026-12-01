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
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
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
 public static final BooleanProperty START=BooleanProperty.create("winding_start"), END=BooleanProperty.create("winding_end");
 static final int[] DOT={14,1,4,16,7,12}, RETURN={14,9,4,16,15,12}, BODY={1,0,1,15,16,15};
 final boolean secondary;
 public LinkedCoilBlock(Properties p,boolean s){super(p);secondary=s;registerDefaultState(defaultBlockState().setValue(AXIS_DIRECTION,Direction.UP).setValue(PORT_ROTATION,0).setValue(START,true).setValue(END,true));}
 @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(AXIS_DIRECTION,PORT_ROTATION,START,END);}
 @Override public BlockState getStateForPlacement(BlockPlaceContext c){
   Direction axis=c.getClickedFace(),side=axis.getAxis()==Direction.Axis.Y?c.getHorizontalDirection().getOpposite():Direction.UP;
   var s=defaultBlockState().setValue(AXIS_DIRECTION,axis).setValue(PORT_ROTATION,PortGeometry.spinFor(axis,side));
   return ends(s,c.getLevel(),c.getClickedPos());
 }
 static boolean joins(BlockState a,BlockState b){return a.getBlock()==b.getBlock()&&a.getBlock() instanceof LinkedCoilBlock&&a.getValue(AXIS_DIRECTION)==b.getValue(AXIS_DIRECTION);}
 static BlockState ends(BlockState s,LevelAccessor l,BlockPos p){
   Direction d=s.getValue(AXIS_DIRECTION);
   return s.setValue(START,!joins(s,l.getBlockState(p.relative(d.getOpposite())))).setValue(END,!joins(s,l.getBlockState(p.relative(d))));
 }
 @Override public BlockState updateShape(BlockState s,Direction d,BlockState other,LevelAccessor l,BlockPos p,BlockPos q){
   var axis=s.getValue(AXIS_DIRECTION);
   if(d==axis)return s.setValue(END,!joins(s,other));
   if(d==axis.getOpposite())return s.setValue(START,!joins(s,other));
   return s;
 }
 static int returnIndex(BlockState s){return s.getValue(START)?1:0;}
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
       var terminals=new java.util.ArrayList<TerminalBoundingBox>(2);
       if(s.getValue(START))terminals.add(PortGeometry.terminal("DOT / winding start",0xe4b56d,DOT,axis,spin));
       if(s.getValue(END))terminals.add(PortGeometry.terminal("RETURN / winding end",0xc47948,RETURN,axis,spin));
       return terminals.toArray(TerminalBoundingBox[]::new);})
     .withShapeMapper(s->{Direction axis=s.getValue(AXIS_DIRECTION);int spin=s.getValue(PORT_ROTATION);
       var shape=PortGeometry.shape(BODY,axis,spin);if(s.getValue(START))shape=Shapes.or(shape,PortGeometry.shape(DOT,axis,spin));if(s.getValue(END))shape=Shapes.or(shape,PortGeometry.shape(RETURN,axis,spin));return shape;}).build());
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
