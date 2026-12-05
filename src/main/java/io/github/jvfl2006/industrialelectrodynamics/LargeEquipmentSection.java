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
/** Legacy interface adapter; physical section lifecycle and properties are shared. */
class LargeEquipmentSection extends IedLargeEquipmentSection implements IElectric {
 private static class Small extends LargeEquipmentSection {Small(Properties p,LargeEquipmentLayout k){super(p,k);} @Override IntegerProperty cellProperty(){return SMALL_CELL;}}
 private static class Medium extends LargeEquipmentSection {Medium(Properties p,LargeEquipmentLayout k){super(p,k);} @Override IntegerProperty cellProperty(){return MEDIUM_CELL;}}
 private static final class Legacy extends LargeEquipmentSection {Legacy(Properties p,LargeEquipmentLayout k){super(p,k);} @Override IntegerProperty cellProperty(){return LEGACY_CELL;}}
 private static final class BatterySmall extends Small {BatterySmall(Properties p,LargeEquipmentLayout k){super(p,k);} @Override boolean hasBatteryVisual(){return true;}}
 private static final class BatteryMedium extends Medium {BatteryMedium(Properties p,LargeEquipmentLayout k){super(p,k);} @Override boolean hasBatteryVisual(){return true;}}
 static LargeEquipmentSection create(Properties p,LargeEquipmentLayout k){
  if(k.id.startsWith("lead_battery_"))return k.cells()<=16?new BatterySmall(p,k):new BatteryMedium(p,k);
  return k.cells()<=16?new Small(p,k):k.cells()<=64?new Medium(p,k):k.cells()<=112?new Legacy(p,k):new LargeEquipmentSection(p,k);
 }
 LargeEquipmentSection(Properties p,LargeEquipmentLayout k){super(p,k);}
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
 @Override public InteractionResult onWrenched(BlockState s,UseOnContext c){return InteractionResult.FAIL;}
}
