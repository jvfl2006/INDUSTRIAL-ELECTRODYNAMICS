package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.core.registries.Registries;
import io.github.jvfl2006.industrialelectrodynamics.physics.MaterialProfile;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
/** Tags are read live from the datapack registry; no persistent classification cache.
 * Explicit IED insulation overrides take precedence over broad shared metal tags.
 * Material classification never asserts a solver connection or earth reference. */
public final class ElectricalMaterialRegistry {
 public enum Material { CONDUCTOR, INSULATOR, INSULATED_CONDUCTOR, SEMICONDUCTOR, UNKNOWN }
 private static TagKey<Block> block(String id){return TagKey.create(Registries.BLOCK,new ResourceLocation(id));}
 private static TagKey<Item> item(String id){return TagKey.create(Registries.ITEM,new ResourceLocation(id));}
 public static final TagKey<Block> CONDUCTORS=block("industrialelectrodynamics:conductors"),INSULATORS=block("industrialelectrodynamics:insulators"),
  INSULATED=block("industrialelectrodynamics:insulated_conductors"),SEMICONDUCTORS=block("industrialelectrodynamics:semiconductors"),
  EARTH=block("industrialelectrodynamics:grounding_electrodes");
 public static final TagKey<Item> CONDUCTOR_ITEMS=item("industrialelectrodynamics:conductors"),INSULATOR_ITEMS=item("industrialelectrodynamics:insulators"),
  INSULATED_ITEMS=item("industrialelectrodynamics:insulated_conductors"),SEMICONDUCTOR_ITEMS=item("industrialelectrodynamics:semiconductors"),
  CONDUCTIVE_ARMOR=item("industrialelectrodynamics:conductive_armor"),INSULATING_ARMOR=item("industrialelectrodynamics:insulating_armor");
 public static Material classify(ItemStack s){
  if(s.isEmpty())return Material.UNKNOWN;
  if(s.is(INSULATED_ITEMS))return Material.INSULATED_CONDUCTOR;
  if(s.is(INSULATOR_ITEMS))return Material.INSULATOR;
  if(s.is(SEMICONDUCTOR_ITEMS))return Material.SEMICONDUCTOR;
  if(s.is(CONDUCTOR_ITEMS)||s.is(CONDUCTIVE_ARMOR))return Material.CONDUCTOR;
  return Material.UNKNOWN;
 }
 public static Material classify(BlockState s){
  if(s.isAir())return Material.UNKNOWN;
  if(s.getBlock() instanceof LargeTowerBlock tower&&!tower.part.equals("tower_foundation"))return Material.CONDUCTOR;
  if(s.getBlock() instanceof LargeEquipmentSection sec&&sec.layout.tower&&sec.layout!=LargeEquipmentLayout.TOWER_FOUNDATION&&!sec.layout.shape(s.getValue(LargeEquipmentSection.CELL),s.getValue(LargeEquipmentSection.FACING)).isEmpty())return Material.CONDUCTOR;
  if(s.is(INSULATED))return Material.INSULATED_CONDUCTOR;
  if(s.is(INSULATORS))return Material.INSULATOR;
  if(s.is(SEMICONDUCTORS))return Material.SEMICONDUCTOR;
  // A block item can carry a shared tag even when the corresponding block does not.
  var itemMaterial=classify(new ItemStack(s.getBlock().asItem()));
  if(itemMaterial==Material.INSULATOR||itemMaterial==Material.INSULATED_CONDUCTOR||itemMaterial==Material.SEMICONDUCTOR)return itemMaterial;
  if(s.is(CONDUCTORS)||s.is(EARTH)||itemMaterial==Material.CONDUCTOR)return Material.CONDUCTOR;
  return Material.UNKNOWN;
 }
 private static final TagKey<Block> HIGH_METAL=block("industrialelectrodynamics:high_conductivity_metals"),RESISTIVE=block("industrialelectrodynamics:resistive_conductors");
 private static final TagKey<Item> HIGH_METAL_ITEMS=item("industrialelectrodynamics:high_conductivity_metals"),RESISTIVE_ITEMS=item("industrialelectrodynamics:resistive_conductors");
 public static MaterialProfile profile(BlockState s){
  return switch(classify(s)){
   case CONDUCTOR -> {var i=new ItemStack(s.getBlock().asItem());yield s.is(RESISTIVE)||i.is(RESISTIVE_ITEMS)?MaterialProfile.RESISTIVE:s.is(HIGH_METAL)||i.is(HIGH_METAL_ITEMS)?MaterialProfile.HIGH_METAL:MaterialProfile.METAL;}
   case INSULATOR -> MaterialProfile.DIELECTRIC;case INSULATED_CONDUCTOR -> MaterialProfile.COATED;case SEMICONDUCTOR -> MaterialProfile.SEMICONDUCTOR;case UNKNOWN -> MaterialProfile.UNKNOWN;
  };
 }
 public static boolean conductor(BlockState s){return classify(s)==Material.CONDUCTOR;}
 public static boolean electrode(BlockState s){return s.is(EARTH);}
}
