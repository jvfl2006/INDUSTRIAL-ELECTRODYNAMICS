package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
/** Fictional protection rules; not real PPE specifications. */
final class SafetyGear{
 static boolean gloves(Player p){return p.getOffhandItem().is(LabRegistry.INSULATING_GLOVES.get())||p.getMainHandItem().is(LabRegistry.INSULATING_GLOVES.get())||p.getOffhandItem().is(LabRegistry.INSULATING_SHIELD.get());}
 static boolean boots(Player p){return p.getItemBySlot(EquipmentSlot.FEET).is(LabRegistry.INSULATING_BOOTS.get());}
 static boolean suit(Player p){return p.getItemBySlot(EquipmentSlot.CHEST).is(LabRegistry.ARC_JACKET.get())&&p.getItemBySlot(EquipmentSlot.HEAD).is(LabRegistry.ARC_HELMET.get())&&p.getItemBySlot(EquipmentSlot.LEGS).is(LabRegistry.ARC_LEGGINGS.get());}
 static double continuity(Player p){var items=new Item[]{LabRegistry.FARADAY_HELMET.get(),LabRegistry.FARADAY_JACKET.get(),LabRegistry.FARADAY_LEGGINGS.get(),LabRegistry.FARADAY_BOOTS.get()};var slots=new EquipmentSlot[]{EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET};double c=1;for(int j=0;j<slots.length;j++){var s=p.getItemBySlot(slots[j]);if(!s.is(items[j]))return 0;c=Math.min(c,1-s.getDamageValue()/(double)Math.max(1,s.getMaxDamage()));}return Math.max(0,c);}
 static boolean wet(Player p){return p.isInWaterOrRain();}
 static final class Armor extends ArmorItem{
   Armor(Type type){super(ArmorMaterials.LEATHER,type,new Item.Properties().durability(240));}
   @Override public String getArmorTexture(ItemStack stack,Entity entity,EquipmentSlot slot,@Nullable String type){return "industrialelectrodynamics:textures/models/armor/ied_arc_layer_"+(slot==EquipmentSlot.LEGS?2:1)+".png";}
 }
 static void wear(Player p,double energy){if(energy<1e4)return;int amount=(int)Math.min(12,1+Math.log10(energy));
   for(var slot:new EquipmentSlot[]{EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET}){var s=p.getItemBySlot(slot);if(s.getItem() instanceof Armor)s.hurtAndBreak(amount,p,q->q.broadcastBreakEvent(slot));}
   var h=p.getOffhandItem();if(h.is(LabRegistry.INSULATING_GLOVES.get())||h.is(LabRegistry.INSULATING_SHIELD.get()))h.hurtAndBreak(amount,p,q->q.broadcastBreakEvent(EquipmentSlot.OFFHAND));
 }
}
