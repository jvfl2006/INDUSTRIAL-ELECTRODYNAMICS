package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
/** Sections never own circuit nodes; all placement forwards to original master. */
class IedLargeEquipmentSection extends Block implements IedTerminalProvider {
 static final IntegerProperty CELL=IntegerProperty.create("cell",1,LargeEquipmentLayout.MAX_CELLS-1);
 static final IntegerProperty SMALL_CELL=IntegerProperty.create("cell",1,15), MEDIUM_CELL=IntegerProperty.create("cell",1,63), LEGACY_CELL=IntegerProperty.create("cell",1,111);
 // The virtual property selector is safe during Block construction: subclasses use only static constants.
 IntegerProperty cellProperty(){return CELL;}
 private static class Small extends IedLargeEquipmentSection {Small(Properties p,LargeEquipmentLayout k){super(p,k);} @Override IntegerProperty cellProperty(){return SMALL_CELL;}}
 private static class Medium extends IedLargeEquipmentSection {Medium(Properties p,LargeEquipmentLayout k){super(p,k);} @Override IntegerProperty cellProperty(){return MEDIUM_CELL;}}
 private static final class Legacy extends IedLargeEquipmentSection {Legacy(Properties p,LargeEquipmentLayout k){super(p,k);} @Override IntegerProperty cellProperty(){return LEGACY_CELL;}}
 private static final class BatterySmall extends Small {BatterySmall(Properties p,LargeEquipmentLayout k){super(p,k);} @Override boolean hasBatteryVisual(){return true;}}
 private static final class BatteryMedium extends Medium {BatteryMedium(Properties p,LargeEquipmentLayout k){super(p,k);} @Override boolean hasBatteryVisual(){return true;}}
 boolean hasBatteryVisual(){return false;}
 private static IedLargeEquipmentSection createNative(Properties p,LargeEquipmentLayout k){
  if(k.id.startsWith("lead_battery_")||k.id.startsWith("cell_battery_"))return k.cells()<=16?new BatterySmall(p,k):new BatteryMedium(p,k);
  return k.cells()<=16?new Small(p,k):k.cells()<=64?new Medium(p,k):k.cells()<=112?new Legacy(p,k):new IedLargeEquipmentSection(p,k);
 }
 private static java.util.function.BiFunction<Properties,LargeEquipmentLayout,IedLargeEquipmentSection> legacyFactory;
 static void installLegacyFactory(java.util.function.BiFunction<Properties,LargeEquipmentLayout,IedLargeEquipmentSection> factory){
  if(legacyFactory!=null)throw new IllegalStateException("section factory already installed");
  legacyFactory=java.util.Objects.requireNonNull(factory);
 }
 static IedLargeEquipmentSection createRegistered(Properties p,LargeEquipmentLayout layout){
  if(NativePreviewPolicy.freshRegistration())return createNative(p,layout);
  if(legacyFactory==null)throw new IllegalStateException("legacy section factory unavailable");
  return legacyFactory.apply(p,layout);
 }
 static final DirectionProperty FACING=BlockStateProperties.HORIZONTAL_FACING;
 final LargeEquipmentLayout layout;
 IedLargeEquipmentSection(Properties p,LargeEquipmentLayout k){super(p);layout=k;var s=defaultBlockState().setValue(FACING,Direction.NORTH).setValue(cellProperty(),1);if(hasBatteryVisual())s=s.setValue(BatteryVisualProperties.SEALED,false).setValue(BatteryVisualProperties.REVERSED,false);registerDefaultState(s);}
 @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACING,cellProperty());if(hasBatteryVisual())b.add(BatteryVisualProperties.SEALED,BatteryVisualProperties.REVERSED);}
 BlockPos master(BlockPos p,BlockState s){return layout.master(p,s.getValue(FACING),s.getValue(cellProperty()));}
 @Override public BlockPos nativeMaster(BlockPos p,BlockState s){return master(p,s);}
 @Override public boolean acceptsNativeCable(BlockState s,NativeCableMaterial material){return !layout.tower&&terminalCount()>0;}
 final boolean valid(Level l,BlockPos p,BlockState s){var q=master(p,s);var state=NativeLoadedWorld.state(l,q);return s.getValue(cellProperty())<layout.cells()&&state!=null&&LargeEquipmentAssembly.layout(state)==layout&&LargeEquipmentAssembly.facing(state)==s.getValue(FACING);}
 @Override public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){return layout.shape(s.getValue(cellProperty()),s.getValue(FACING));}
 @Override public int terminalCount(){return layout.portCount();}
 public IedTerminalBox nativeTerminal(BlockState s,int i){return hasBatteryVisual()?layout.localBatteryTerminal(i,s.getValue(FACING),s.getValue(cellProperty()),s.getValue(BatteryVisualProperties.REVERSED)):layout.localTerminal(i,s.getValue(FACING),s.getValue(cellProperty()));}
 @Override public void onPlace(BlockState s,Level l,BlockPos p,BlockState old,boolean moving){super.onPlace(s,l,p,old,moving);if(!l.isClientSide)l.scheduleTick(p,this,40);}
 @Override public void tick(BlockState s,ServerLevel l,BlockPos p,RandomSource random){var q=master(p,s);if(l.hasChunkAt(q)&&!valid(l,p,s)){l.removeBlock(p,false);return;}if(hasBatteryVisual()){var master=NativeLoadedWorld.state(l,q);if(master!=null&&master.hasProperty(BatteryVisualProperties.SEALED)){var next=s.setValue(BatteryVisualProperties.SEALED,master.getValue(BatteryVisualProperties.SEALED)).setValue(BatteryVisualProperties.REVERSED,master.getValue(BatteryVisualProperties.REVERSED));if(next!=s)l.setBlock(p,next,2);}}l.scheduleTick(p,this,200);}
 @Override public void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moving){if(!s.is(next.getBlock())&&!l.isClientSide&&!LargeEquipmentAssembly.removing(l)){NativeAuthorityRuntime.routeSectionRemoved(l,master(p,s),p,s);if(valid(l,p,s))l.destroyBlock(master(p,s),true);}super.onRemove(s,l,p,next,moving);}
 @Override public PushReaction getPistonPushReaction(BlockState s){return PushReaction.BLOCK;}
 @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player pl,InteractionHand h,BlockHitResult hit){
  if(!valid(l,p,s))return InteractionResult.PASS;var q=master(p,s);var state=l.getBlockState(q);
  return layout.tower?InteractionResult.PASS:state.getBlock().use(state,l,q,pl,h,hit);
 }
}
