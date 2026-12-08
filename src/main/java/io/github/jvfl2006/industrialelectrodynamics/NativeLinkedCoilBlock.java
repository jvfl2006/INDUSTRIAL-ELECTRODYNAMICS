package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.base.IedEntityBlock;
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

/** Two real local terminals per coil. Facing determines winding dot and core axis. */
public final class NativeLinkedCoilBlock extends IedDeviceBlock implements IedEntityBlock<IedDeviceBlockEntity>{
 public static final DirectionProperty AXIS_DIRECTION=CoilGeometry.AXIS_DIRECTION;
 public static final IntegerProperty PORT_ROTATION=CoilGeometry.PORT_ROTATION;
 public static final BooleanProperty START=CoilGeometry.START, END=CoilGeometry.END;
 static final int[] DOT={14,1,4,16,7,12}, RETURN={14,9,4,16,15,12}, BODY={1,0,1,15,16,15};
 final boolean secondary;
 public NativeLinkedCoilBlock(Properties p,boolean s){super(p);secondary=s;registerDefaultState(defaultBlockState().setValue(AXIS_DIRECTION,Direction.UP).setValue(PORT_ROTATION,0).setValue(START,true).setValue(END,true));}
 @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(AXIS_DIRECTION,PORT_ROTATION,START,END);}
 @Override public BlockState getStateForPlacement(BlockPlaceContext c){
   Direction axis=c.getClickedFace(),side=axis.getAxis()==Direction.Axis.Y?c.getHorizontalDirection().getOpposite():Direction.UP;
   var s=defaultBlockState().setValue(AXIS_DIRECTION,axis).setValue(PORT_ROTATION,PortGeometry.spinFor(axis,side));
   return ends(s,c.getLevel(),c.getClickedPos());
 }
 static boolean joins(BlockState a,BlockState b){return a.getBlock()==b.getBlock()&&a.getBlock() instanceof NativeLinkedCoilBlock&&a.getValue(AXIS_DIRECTION)==b.getValue(AXIS_DIRECTION);}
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
 static int returnIndex(BlockState s){return 1;}
 @Override public void onPlace(BlockState s,Level l,BlockPos p,BlockState old,boolean moving){
   super.onPlace(s,l,p,old,moving);
   if(!old.is(this))NativeAuthorityRuntime.supervisorFootprintChanged(l,p);
 }
 @Override public void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moving){
   if(!next.is(this))NativeAuthorityRuntime.supervisorFootprintChanged(l,p);
   super.onRemove(s,l,p,next,moving);
 }
 @Override public BlockState rotate(BlockState s,Rotation r){
   Direction axis=s.getValue(AXIS_DIRECTION),side=PortGeometry.side(axis,s.getValue(PORT_ROTATION));
   Direction next=r.rotate(axis);return s.setValue(AXIS_DIRECTION,next).setValue(PORT_ROTATION,PortGeometry.spinFor(next,r.rotate(side)));
 }
 @Override public BlockState mirror(BlockState s,Mirror m){
   Direction axis=s.getValue(AXIS_DIRECTION),side=PortGeometry.side(axis,s.getValue(PORT_ROTATION));
   Direction next=m.mirror(axis);return s.setValue(AXIS_DIRECTION,next).setValue(PORT_ROTATION,PortGeometry.spinFor(next,m.mirror(side)));
 }
 void initializeTerminals(){CoilGeometry.initialize(this);}
 @Override public Class<IedDeviceBlockEntity> getBlockEntityClass(){return IedDeviceBlockEntity.class;}
 @Override public BlockEntityType<? extends IedDeviceBlockEntity> getBlockEntityType(){return LabRegistry.COIL_ENTITY.get();}
 @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player player,InteractionHand h,BlockHitResult hit){
   if(!player.getItemInHand(h).isEmpty())return InteractionResult.PASS;
   if(!l.isClientSide&&player instanceof ServerPlayer sp&&l.getBlockEntity(p) instanceof NativeLinkedCoilEntity e)
     sp.displayClientMessage(Component.literal(e.description()),true);
   return InteractionResult.sidedSuccess(l.isClientSide);
 }
}
