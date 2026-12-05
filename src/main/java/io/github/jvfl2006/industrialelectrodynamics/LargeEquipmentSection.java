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
import org.patryk3211.powergrid.electricity.base.*;
/** Sections never own circuit nodes; all placement forwards to original master. */
class LargeEquipmentSection extends Block implements IElectric,IedTerminalProvider {
 static final IntegerProperty CELL=IntegerProperty.create("cell",1,LargeEquipmentLayout.MAX_CELLS-1);
 static final IntegerProperty SMALL_CELL=IntegerProperty.create("cell",1,15), MEDIUM_CELL=IntegerProperty.create("cell",1,63), LEGACY_CELL=IntegerProperty.create("cell",1,111);
 // The virtual property selector is safe during Block construction: subclasses use only static constants.
 IntegerProperty cellProperty(){return CELL;}
 private static class Small extends LargeEquipmentSection {Small(Properties p,LargeEquipmentLayout k){super(p,k);} @Override IntegerProperty cellProperty(){return SMALL_CELL;}}
 private static class Medium extends LargeEquipmentSection {Medium(Properties p,LargeEquipmentLayout k){super(p,k);} @Override IntegerProperty cellProperty(){return MEDIUM_CELL;}}
 private static final class Legacy extends LargeEquipmentSection {Legacy(Properties p,LargeEquipmentLayout k){super(p,k);} @Override IntegerProperty cellProperty(){return LEGACY_CELL;}}
 private static final class BatterySmall extends Small {BatterySmall(Properties p,LargeEquipmentLayout k){super(p,k);} @Override boolean hasBatteryVisual(){return true;}}
 private static final class BatteryMedium extends Medium {BatteryMedium(Properties p,LargeEquipmentLayout k){super(p,k);} @Override boolean hasBatteryVisual(){return true;}}
 boolean hasBatteryVisual(){return false;}
 static LargeEquipmentSection create(Properties p,LargeEquipmentLayout k){
  if(k.id.startsWith("lead_battery_"))return k.cells()<=16?new BatterySmall(p,k):new BatteryMedium(p,k);
  return k.cells()<=16?new Small(p,k):k.cells()<=64?new Medium(p,k):k.cells()<=112?new Legacy(p,k):new LargeEquipmentSection(p,k);
 }
 static final DirectionProperty FACING=BlockStateProperties.HORIZONTAL_FACING;
 final LargeEquipmentLayout layout;
 LargeEquipmentSection(Properties p,LargeEquipmentLayout k){super(p);layout=k;var s=defaultBlockState().setValue(FACING,Direction.NORTH).setValue(cellProperty(),1);if(hasBatteryVisual())s=s.setValue(BatteryCaseBlock.SEALED,false).setValue(BatteryCaseBlock.REVERSED,false);registerDefaultState(s);}
 @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACING,cellProperty());if(hasBatteryVisual())b.add(BatteryCaseBlock.SEALED,BatteryCaseBlock.REVERSED);}
 BlockPos master(BlockPos p,BlockState s){return layout.master(p,s.getValue(FACING),s.getValue(cellProperty()));}
 @Override public BlockPos nativeMaster(BlockPos p,BlockState s){return master(p,s);}
 @Override public boolean acceptsNativeCable(BlockState s,NativeCableMaterial material){return !layout.tower&&terminalCount()>0;}
 private boolean valid(Level l,BlockPos p,BlockState s){var q=master(p,s);return s.getValue(cellProperty())<layout.cells()&&l.hasChunkAt(q)&&LargeEquipmentAssembly.layout(l.getBlockState(q))==layout&&LargeEquipmentAssembly.facing(l.getBlockState(q))==s.getValue(FACING);}
 @Override public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){return layout.shape(s.getValue(cellProperty()),s.getValue(FACING));}
 @Override public int terminalCount(){return layout.portCount();}
 public IedTerminalBox nativeTerminal(BlockState s,int i){return hasBatteryVisual()?layout.localBatteryTerminal(i,s.getValue(FACING),s.getValue(cellProperty()),s.getValue(BatteryCaseBlock.REVERSED)):layout.localTerminal(i,s.getValue(FACING),s.getValue(cellProperty()));}
 @Override public ITerminalPlacement terminal(BlockState s,int i){return LegacyTerminalAdapter.single(nativeTerminal(s,i));}
 @Override public int terminalIndexAt(BlockState s,net.minecraft.world.phys.Vec3 point){
    return nativeTerminalIndexAt(s,point);
 }
 @Override public ITerminalPlacement terminalAt(BlockState s,net.minecraft.world.phys.Vec3 point){return terminal(s,terminalIndexAt(s,point));}
 @Override public boolean accepts(ItemStack stack){return !layout.tower&&(LabRegistry.isIndustrialWire(stack)||IElectric.super.accepts(stack));}
 @Override public ElectricBehaviour getBehaviour(Level l,BlockPos p,BlockState s){if(!valid(l,p,s))return null;var q=master(p,s);var e=IElectric.getAt(l,q);return e==null?null:e.getBehaviour(l,q,l.getBlockState(q));}
 @Override public InteractionResult onWire(BlockState s,UseOnContext c){
  if(c.getLevel() instanceof ServerLevel level&&NativeAuthorityRuntime.suppressed(level))return IedCablePlacement.useNative(level,this,s,c);
  if(layout.tower||!valid(c.getLevel(),c.getClickedPos(),s))return InteractionResult.PASS;
  int i=terminalIndexAt(s,c.getClickLocation().subtract(c.getClickedPos().getX(),c.getClickedPos().getY(),c.getClickedPos().getZ()));if(i<0)return InteractionResult.PASS;
  var q=master(c.getClickedPos(),s);var hit=new BlockHitResult(c.getClickLocation(),c.getClickedFace(),q,false);var electric=IElectric.getAt(c.getLevel(),q);
  return electric==null?InteractionResult.FAIL:electric.onWire(c.getLevel().getBlockState(q),new UseOnContext(c.getPlayer(),c.getHand(),hit));
 }
 @Override public void onPlace(BlockState s,Level l,BlockPos p,BlockState old,boolean moving){super.onPlace(s,l,p,old,moving);if(!l.isClientSide)l.scheduleTick(p,this,40);}
 @Override public void tick(BlockState s,ServerLevel l,BlockPos p,RandomSource random){var q=master(p,s);if(l.hasChunkAt(q)&&!valid(l,p,s)){l.removeBlock(p,false);return;}if(hasBatteryVisual()&&l.hasChunkAt(q)){var master=l.getBlockState(q);if(master.hasProperty(BatteryCaseBlock.SEALED)){var next=s.setValue(BatteryCaseBlock.SEALED,master.getValue(BatteryCaseBlock.SEALED)).setValue(BatteryCaseBlock.REVERSED,master.getValue(BatteryCaseBlock.REVERSED));if(next!=s)l.setBlock(p,next,2);}}l.scheduleTick(p,this,200);}
 @Override public void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moving){if(!s.is(next.getBlock())&&!l.isClientSide&&!LargeEquipmentAssembly.removing(l)){if(!NativeAuthorityRuntime.sectionRemoved(l,master(p,s),p,s))PersistentGridRuntime.sectionRemoved(l,master(p,s),p);if(valid(l,p,s))l.destroyBlock(master(p,s),true);}super.onRemove(s,l,p,next,moving);}
 @Override public PushReaction getPistonPushReaction(BlockState s){return PushReaction.BLOCK;}
 @Override public InteractionResult onWrenched(BlockState s,UseOnContext c){return InteractionResult.FAIL;}
 @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player pl,InteractionHand h,BlockHitResult hit){
  if(!valid(l,p,s))return InteractionResult.PASS;var q=master(p,s);var state=l.getBlockState(q);
  if(state.getBlock() instanceof GridBlock g)return g.use(state,l,q,pl,h,hit);if(state.getBlock() instanceof ResistorBlock r)return r.use(state,l,q,pl,h,hit);if(state.getBlock() instanceof BatteryCaseBlock b)return b.use(state,l,q,pl,h,hit);return InteractionResult.PASS;
 }
}
