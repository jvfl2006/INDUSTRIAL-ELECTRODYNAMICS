package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;

/** Durable double-entry receipts. Player NBT records the debit and remaining
 * credit together with inventory; authority NBT records the committed edit.
 * Credits are released only after its graph checkpoint is durable. */
final class NativeInventoryJournal {
    private static final String KEY="IEDInventoryTransactions";
    record Material(String item,int count){
        Material{if(ResourceLocation.tryParse(item)==null||count<=0||count>1_000_000)throw new IllegalArgumentException("inventory receipt material");}
        static Material of(Item item,int count){return new Material(BuiltInRegistries.ITEM.getKey(item).toString(),count);}
        Item resolve(){var value=BuiltInRegistries.ITEM.get(new ResourceLocation(item));if(value==Items.AIR)throw new IllegalArgumentException("unknown receipt item "+item);return value;}
        CompoundTag write(){var n=new CompoundTag();n.putString("item",item);n.putInt("count",count);return n;}
        static Material read(CompoundTag n){return new Material(n.getString("item"),n.getInt("count"));}
    }
    record Ticket(UUID id,UUID player,UUID generation,String dimension,List<Material> debit,List<Material> credit){
        Ticket{Objects.requireNonNull(id);Objects.requireNonNull(player);Objects.requireNonNull(generation);
            if(ResourceLocation.tryParse(dimension)==null)throw new IllegalArgumentException("receipt dimension");
            debit=List.copyOf(debit);credit=List.copyOf(credit);if(debit.size()>64||credit.size()>64)throw new IllegalArgumentException("receipt capacity");
        }
        CompoundTag write(){var n=new CompoundTag();n.putUUID("id",id);n.putUUID("player",player);n.putUUID("generation",generation);n.putString("dimension",dimension);n.put("debit",materials(debit));n.put("credit",materials(credit));return n;}
        static Ticket read(CompoundTag n){return new Ticket(n.getUUID("id"),n.getUUID("player"),n.getUUID("generation"),n.getString("dimension"),readMaterials(n.getList("debit",10)),readMaterials(n.getList("credit",10)));}
    }
    private static ListTag materials(List<Material> input){var out=new ListTag();for(var m:input)out.add(m.write());return out;}
    private static List<Material> readMaterials(ListTag input){var out=new ArrayList<Material>();for(var m:input)out.add(Material.read((CompoundTag)m));return List.copyOf(out);}
    static Ticket create(ServerLevel level,Player player,NativeAuthoritySavedData authority,List<Material> debit,List<Material> credit){
        return new Ticket(UUID.randomUUID(),player.getUUID(),authority.generation(),level.dimension().location().toString(),debit,credit);
    }
    private static CompoundTag journal(Player player){
        var root=player.getPersistentData();var persisted=root.getCompound(Player.PERSISTED_NBT_TAG);
        if(!root.contains(Player.PERSISTED_NBT_TAG,10))root.put(Player.PERSISTED_NBT_TAG,persisted);
        var journal=persisted.getCompound(KEY);if(!persisted.contains(KEY,10))persisted.put(KEY,journal);return journal;
    }
    private static CompoundTag entry(Ticket ticket){
        var n=new CompoundTag();n.put("ticket",ticket.write());n.put("remaining",materials(ticket.credit()));return n;
    }
    /** Called on the same server turn as the actual inventory debit, after
     * mailbox admission. Pending entries survive player logout and restart. */
    static void reserve(Player player,NativeAuthoritySavedData authority,Ticket ticket){
        if(!ticket.player().equals(player.getUUID()))throw new IllegalArgumentException("receipt player");
        authority.trackInventory(ticket);var n=entry(ticket);n.putBoolean("paid",true);journal(player).put(ticket.id().toString(),n);
        player.getInventory().setChanged();
    }
    static void complete(NativeAuthoritySavedData authority,Ticket ticket,RuntimeException error){authority.finishInventory(ticket,error==null);}
    private static boolean collect(ServerPlayer player,List<Material> debit){
        var required=new LinkedHashMap<Item,Integer>();
        for(var m:debit)required.merge(m.resolve(),m.count(),Math::addExact);
        for(var e:required.entrySet())if(player.getInventory().countItem(e.getKey())<e.getValue())return false;
        for(var e:required.entrySet())ContainerHelper.clearOrCountMatchingItems(player.getInventory(),s->s.is(e.getKey()),e.getValue(),false);
        player.getInventory().setChanged();return true;
    }
    /** Delivery never drops items into a second independently saved entity.
     * Partial deliveries keep their residual count in the atomic player NBT. */
    private static boolean deliver(ServerPlayer player,CompoundTag n){
        var remaining=new ArrayList<Material>();
        for(var m:readMaterials(n.getList("remaining",10))){
            var item=m.resolve();int count=m.count();
            while(count>0){int amount=Math.min(count,item.getMaxStackSize());var stack=new ItemStack(item,amount);
                player.getInventory().add(stack);int moved=amount-stack.getCount();count-=moved;if(moved<amount)break;
            }
            if(count>0)remaining.add(new Material(m.item(),count));
        }
        n.put("remaining",materials(remaining));player.getInventory().setChanged();return remaining.isEmpty();
    }
    static void reconcile(ServerPlayer player){
        var ledger=journal(player);
        for(var level:player.getServer().getAllLevels()){
            var authority=NativeAuthorityRuntime.durable(level);if(authority==null||!authority.healthy())continue;
            // Graph saved before player: reconstruct the missing debit marker.
            for(var ticket:authority.inventoryReceipts(player.getUUID())){
                if(!authority.inventoryDurable(ticket.id()))continue;
                var key=ticket.id().toString();if(!ledger.contains(key,10))ledger.put(key,entry(ticket));
            }
            for(var key:List.copyOf(ledger.getAllKeys())){
                var n=ledger.getCompound(key);if(n.getBoolean("done"))continue;
                var ticket=Ticket.read(n.getCompound("ticket"));
                if(!ticket.player().equals(player.getUUID())||!ticket.generation().equals(authority.generation())||
                    !ticket.dimension().equals(level.dimension().location().toString()))continue;
                if(authority.inventoryPending(ticket.id()))continue;
                if(authority.inventoryAccepted(ticket.id())){
                    if(!authority.inventoryDurable(ticket.id()))continue;
                    if(!n.getBoolean("paid")){if(!collect(player,ticket.debit()))continue;n.putBoolean("paid",true);}
                    if(deliver(player,n))n.putBoolean("done",true);
                }else{
                    // Player saved first, graph command was never committed.
                    // Refund only what was actually reserved in that player save.
                    if(!n.getBoolean("paid")){ledger.remove(key);continue;}
                    if(!n.getBoolean("refunding")){n.put("remaining",materials(ticket.debit()));n.putBoolean("refunding",true);}
                    if(deliver(player,n))ledger.remove(key);
                }
            }
        }
    }
}
