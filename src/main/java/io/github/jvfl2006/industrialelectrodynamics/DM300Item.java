package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;

final class DM300Item extends Item {
    DM300Item(Properties p){super(p);}
    @Override public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer){
        consumer.accept(new net.minecraftforge.client.extensions.common.IClientItemExtensions(){
            private net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer renderer;
            @Override public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer(){
                if(renderer==null)renderer=new DM300Renderer();return renderer;
            }
        });
    }
    static CompoundTag data(ItemStack s){var t=s.getTag();return t==null?new CompoundTag():t.getCompound("DM300");}
    static CompoundTag edit(ItemStack s){var root=s.getOrCreateTag();if(!root.contains("DM300",10))root.put("DM300",new CompoundTag());return root.getCompound("DM300");}
    static DM300Mode mode(ItemStack s){return DM300Mode.read(data(s).getString("mode"));}
    static double continuity(CompoundTag t){double v=t.getDouble("continuity");return Double.isFinite(v)&&v>0&&v<=1000?v:30;}
    static int rate(CompoundTag t){int n=t.getInt("rate");return n==2||n==5||n==10||n==20?n:10;}
    static double manualRange(CompoundTag t,DM300Mode mode){double n=t.getDouble("range");return Double.isFinite(n)&&n>0&&n<=1e12?n:Math.max(1,Math.min(1e12,mode.limit));}
    static double ratio(CompoundTag t,String key){double n=t.getDouble(key);return Double.isFinite(n)&&n>0&&n<=1e6?n:1;}
    static int slot(Player p,InteractionHand hand){return hand==InteractionHand.OFF_HAND?40:p.getInventory().selected;}
    static void dimension(ServerPlayer p,CompoundTag t){
        String d=p.level().dimension().location().toString();
        if(!d.equals(t.getString("dimension"))){t.remove("red");t.remove("black");t.remove("wire");t.putString("dimension",d);}
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        var s=player.getItemInHand(hand);
        if(player instanceof ServerPlayer p){
            if(p.isShiftKeyDown()||!mode(s).clamp||!DM300Runtime.selectClamp(p,s))DM300Network.open(p,slot(p,hand));
        }
        return InteractionResultHolder.sidedSuccess(s,level.isClientSide);
    }
    @Override public InteractionResult useOn(UseOnContext c){
        if(c.getLevel().isClientSide)return InteractionResult.SUCCESS;
        if(!(c.getPlayer() instanceof ServerPlayer p)||p.isSpectator())return InteractionResult.FAIL;
        var s=c.getItemInHand();var mode=mode(s);
        if(mode.clamp&&!mode.probes){if(DM300Runtime.selectClamp(p,s))return InteractionResult.SUCCESS;DM300Network.open(p,slot(p,c.getHand()));return InteractionResult.SUCCESS;}
        var l=p.serverLevel();var pos=c.getClickedPos();
        if(NativeAuthorityRuntime.durableOwns(l)){
            if(mode.probes&&NativeDM300Runtime.selectProbe(p,s,pos,c.getClickLocation()))return InteractionResult.SUCCESS;
            if(mode.clamp&&NativeDM300Runtime.selectClamp(p,s))return InteractionResult.SUCCESS;
            DM300Network.open(p,slot(p,c.getHand()));return InteractionResult.SUCCESS;
        }
        var electric=IElectric.getAt(l,pos);
        if(electric!=null){
            int index=-1;double best=.65*.65;Vec3 hit=c.getClickLocation();
            for(int i=0;i<Math.min(32,electric.terminalCount());i++){
                var v=l.getBlockState(pos).getBlock() instanceof IedElectricBlock?NativeEffectGeometry.point(l,pos,i):electric.terminal(l.getBlockState(pos),i)==null?null:IElectric.getTerminalPos(l,pos,i);if(v==null)continue;
                double d=v.distanceToSqr(hit);if(d<best){best=d;index=i;}
            }
            if(index>=0){
                var master=LargeEquipmentAssembly.master(l,pos);
                var ep=new BlockWireEndpoint(master,index);
                if(ep.isValid(l)&&DM300LeadGeometry.reachable(p.getEyePosition(),ep.getExactPosition(l))){
                    var t=edit(s);dimension(p,t);var target=new CompoundTag();
                    target.putLong("pos",master.asLong());target.putInt("terminal",index);target.putString("block",net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(l.getBlockState(master).getBlock()).toString());
                    boolean black=p.isShiftKeyDown();t.put(black?"black":"red",target);p.getInventory().setChanged();
                    DM300Runtime.invalidate(p);
                    p.displayClientMessage(Component.translatable(black?"ied.dm300.black":"ied.dm300.red"),true);
                    return InteractionResult.SUCCESS;
                }
            }
        }
        if(mode.clamp&&DM300Runtime.selectClamp(p,s))return InteractionResult.SUCCESS;
        DM300Network.open(p,slot(p,c.getHand()));return InteractionResult.SUCCESS;
    }
    @Override public void inventoryTick(ItemStack stack,Level level,net.minecraft.world.entity.Entity entity,int slot,boolean selected){
        if(level.isClientSide||!(entity instanceof ServerPlayer p))return;
        ItemStack active=p.getMainHandItem().getItem() instanceof DM300Item?p.getMainHandItem():p.getOffhandItem();
        if(active!=stack||p.isSpectator()||!p.isAlive()){
            var t=data(stack);if(t.contains("red")||t.contains("black")||t.contains("wire")){
                t.remove("red");t.remove("black");t.remove("wire");p.getInventory().setChanged();
            }
        }
    }
    @Override public void appendHoverText(ItemStack stack,Level level,java.util.List<Component> lines,TooltipFlag flag){
        lines.add(Component.translatable("ied.dm300.tooltip.inventory").withStyle(net.minecraft.ChatFormatting.GRAY));
        lines.add(Component.translatable("ied.dm300.tooltip.help").withStyle(net.minecraft.ChatFormatting.GOLD));
        lines.add(Component.literal(mode(stack).label).withStyle(net.minecraft.ChatFormatting.AQUA));
    }
    @Override public boolean shouldCauseReequipAnimation(ItemStack oldStack,ItemStack newStack,boolean slotChanged){return slotChanged||oldStack.getItem()!=newStack.getItem();}
}
