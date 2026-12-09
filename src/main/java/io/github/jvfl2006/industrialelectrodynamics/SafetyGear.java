package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import io.github.jvfl2006.industrialelectrodynamics.physics.ExposureProfile;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
/** Fictional protection rules; not real PPE specifications. */
final class SafetyGear{
 private static TagKey<Item> tag(String n){return TagKey.create(Registries.ITEM,new ResourceLocation(IndustrialElectrodynamics.MOD_ID,n));}
 private static final TagKey<Item> HAND=tag("ppe_hands"),FEET=tag("ppe_feet"),HEAT=tag("ppe_thermal"),FARADAY=tag("ppe_faraday");
 private static final EquipmentSlot[] ARMOR={EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET};
 private static double tagged(ItemStack s,TagKey<Item> t){return !s.is(t)||s.isEmpty()?0:s.isDamageableItem()?Math.max(0,1-s.getDamageValue()/(double)Math.max(1,s.getMaxDamage())):1;}
 static ExposureProfile.Gear profile(LivingEntity e){
  double hands=Math.max(tagged(e.getMainHandItem(),HAND),tagged(e.getOffhandItem(),HAND)),feet=tagged(e.getItemBySlot(EquipmentSlot.FEET),FEET),heat=0,continuity=1;
  for(var slot:ARMOR){var s=e.getItemBySlot(slot);heat+=tagged(s,HEAT)/4;continuity=Math.min(continuity,tagged(s,FARADAY));}
  return new ExposureProfile.Gear(hands,feet,heat,continuity,e.isInWaterOrRain());
 }
 static boolean gloves(LivingEntity e){return profile(e).hands()>0;}
 static boolean boots(LivingEntity e){return profile(e).feet()>0;}
 static boolean suit(LivingEntity e){return profile(e).thermal()>=.70;}
 static double continuity(LivingEntity e){return profile(e).continuity();}
 static boolean wet(LivingEntity e){return e.isInWaterOrRain();}
 static final class Armor extends ArmorItem{
   Armor(Type type){super(ArmorMaterials.LEATHER,type,new Item.Properties().durability(240));}
   @Override public String getArmorTexture(ItemStack stack,Entity entity,EquipmentSlot slot,@Nullable String type){var id=net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.getItem());
     String style=id!=null&&id.getPath().startsWith("faraday_")?"faraday":id!=null&&id.getPath().equals("insulating_boots")?"insulating":"arc";
     return "industrialelectrodynamics:textures/models/armor/ied_"+style+"_layer_"+(slot==EquipmentSlot.LEGS?2:1)+".png";}
 }
 static void wear(LivingEntity e,double energy){
  if(!Double.isFinite(energy)||energy<1e4)return;int amount=(int)Math.min(12,1+Math.log10(energy));
  for(var slot:EquipmentSlot.values()){var s=e.getItemBySlot(slot);if(s.is(HAND)||s.is(FEET)||s.is(HEAT)||s.is(FARADAY))s.hurtAndBreak(amount,e,q->q.broadcastBreakEvent(slot));}
 }
}
