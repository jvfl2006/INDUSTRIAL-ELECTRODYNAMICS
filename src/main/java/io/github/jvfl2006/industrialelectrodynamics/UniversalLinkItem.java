package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.ics.HbmNativePanelLink;
import io.github.jvfl2006.industrialelectrodynamics.ics.HbmTargetResolver;
import io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelEntity;
import io.github.jvfl2006.industrialelectrodynamics.ics.UniversalLinkChannels;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

final class UniversalLinkItem extends Item {
    static final String KIND_READ = "read";
    static final String KIND_CTRL = "ctrl";
    static final String KIND_DEVICE = "dev";

    private final boolean viewer;
    UniversalLinkItem(Properties properties){this(properties,false);}
    UniversalLinkItem(Properties properties,boolean viewer){super(properties);this.viewer=viewer;}
    boolean viewer(){return viewer;}

    static String selected(ItemStack stack){return stack.getOrCreateTag().getString("IedLinkSelected");}
    static String selectedKind(ItemStack stack){
        String k=stack.getOrCreateTag().getString("IedLinkKind");
        return KIND_CTRL.equals(k)?KIND_CTRL:KIND_DEVICE.equals(k)?KIND_DEVICE:KIND_READ;
    }
    static void select(ItemStack stack,String channel){select(stack,channel,KIND_READ);}
    static void select(ItemStack stack,String channel,String kind){
        var tag=stack.getOrCreateTag();
        tag.putString("IedLinkSelected",channel);
        tag.putString("IedLinkKind",KIND_CTRL.equals(kind)?KIND_CTRL:KIND_DEVICE.equals(kind)?KIND_DEVICE:KIND_READ);
    }
    static int slot(ItemStack stack){return Math.max(0,Math.min(5,stack.getOrCreateTag().getInt("IedLinkSlot")));}
    static void slot(ItemStack stack,int slot){if(slot>=0&&slot<6)stack.getOrCreateTag().putInt("IedLinkSlot",slot);}

    static BlockPos source(ServerPlayer player,ItemStack stack){
        var tag=stack.getTag();
        if(tag==null||!tag.contains("IedLinkSource",4)||!tag.getString("IedLinkDimension").equals(player.serverLevel().dimension().location().toString()))return null;
        var pos=BlockPos.of(tag.getLong("IedLinkSource"));
        String block=UniversalLinkChannels.blockId(player.serverLevel(),pos);
        if(block.isEmpty()||!tag.getString("IedLinkBlock").equals(block))return null;
        return pos;
    }

    private static boolean permitted(ServerPlayer player,BlockPos pos){
        return !player.isSpectator()&&player.getAbilities().mayBuild&&player.serverLevel().mayInteract(player,pos)
            &&player.distanceToSqr(pos.getX()+0.5,pos.getY()+0.5,pos.getZ()+0.5)<=64;
    }
    static boolean canEditSource(ServerPlayer player,BlockPos pos){return permitted(player,pos);}

    @Override public InteractionResult onItemUseFirst(ItemStack stack,UseOnContext context){
        if(context.getLevel().isClientSide)return InteractionResult.SUCCESS;
        if(!(context.getPlayer() instanceof ServerPlayer player))return InteractionResult.PASS;
        var level=player.serverLevel();
        BlockPos rawPos=context.getClickedPos();
        if(viewer){UniversalLinkNetwork.sync(player,context.getHand(),true);return InteractionResult.SUCCESS;}
        if(!permitted(player,rawPos))return InteractionResult.FAIL;

        BlockPos pos=HbmTargetResolver.resolvePos(level,rawPos);
        if(pos==null)return InteractionResult.FAIL;
        var chunk=level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
        if(chunk==null)return InteractionResult.FAIL;
        var target=chunk.getBlockEntity(pos);

        if(target instanceof ModularPanel.Tile panel){
            if(panel.allowed(player))PanelWire.open(player,panel);
            return InteractionResult.SUCCESS;
        }
        if(target instanceof ThermalMonitor.Tile || target instanceof LeviathanMonitor.Tile
                || target instanceof RbmkRodConsoleBlock.Tile || target instanceof RbmkRodRotorBlock.Tile
                || target instanceof RbmkLogPanelBlock.Tile){
            return InteractionResult.PASS;
        }

        int nativeSlots=HbmNativePanelLink.capacity(target);
        if(nativeSlots>0){
            boolean controlPanel=HbmNativePanelLink.isControlPanel(target);
            String channel=player.isShiftKeyDown()?"":selected(stack);
            String kind=selectedKind(stack);
            if(!player.isShiftKeyDown()&&channel.isEmpty()){
                player.displayClientMessage(Component.translatable(controlPanel?"ied.link.select_control_first":"ied.link.select_first"),true);
                return InteractionResult.SUCCESS;
            }
            if(!player.isShiftKeyDown()){
                if(controlPanel&&!KIND_CTRL.equals(kind)){
                    player.displayClientMessage(Component.translatable("ied.link.control_panel_needs_ctrl"),true);
                    return InteractionResult.SUCCESS;
                }
                if(!controlPanel&&!KIND_READ.equals(kind)){
                    player.displayClientMessage(Component.translatable("ied.link.read_panel_needs_read"),true);
                    return InteractionResult.SUCCESS;
                }
            }
            int slot=slot(stack);
            if(slot>=nativeSlots){
                player.displayClientMessage(Component.translatable("ied.link.slot_limit",nativeSlots),true);
                return InteractionResult.SUCCESS;
            }
            boolean bound=controlPanel
                ? HbmNativePanelLink.bindControl(level,target,player.getUUID(),channel,slot)
                : HbmNativePanelLink.bind(level,target,player.getUUID(),channel,slot);
            if(bound)
                player.displayClientMessage(Component.translatable(channel.isEmpty()?"ied.link.slot_unlinked":"ied.link.slot_linked",slot+1,channel),true);
            else
                player.displayClientMessage(Component.translatable("ied.link.denied"),true);
            return InteractionResult.SUCCESS;
        }

        // Legacy saved IED panels remain functional but are no longer offered for new placement.
        if(target instanceof IcsPanelEntity panel){
            String channel=player.isShiftKeyDown()?"":selected(stack);
            if(!player.isShiftKeyDown()&&channel.isEmpty()){
                player.displayClientMessage(Component.translatable("ied.link.select_first"),true);return InteractionResult.SUCCESS;
            }
            int slot=slot(stack);
            if(slot>=panel.virtualSlotCapacity()){
                player.displayClientMessage(Component.translatable("ied.link.slot_limit",panel.virtualSlotCapacity()),true);return InteractionResult.SUCCESS;
            }
            if(panel.bindVirtual(player,channel,slot)){
                player.displayClientMessage(Component.translatable(channel.isEmpty()?"ied.link.slot_unlinked":"ied.link.slot_linked",slot+1,channel),true);
            }else player.displayClientMessage(Component.translatable("ied.link.denied"),true);
            return InteractionResult.SUCCESS;
        }

        String id=UniversalLinkChannels.blockId(level,pos);
        if(id.isEmpty()){
            player.displayClientMessage(Component.translatable("ied.link.unsupported"),true);
            return InteractionResult.SUCCESS;
        }
        if(player.getCooldowns().isOnCooldown(this))return InteractionResult.SUCCESS;
        player.getCooldowns().addCooldown(this,10);
        UniversalLinkChannels.observe(level,pos);
        var tag=stack.getOrCreateTag();
        tag.putLong("IedLinkSource",pos.asLong());
        tag.putString("IedLinkDimension",level.dimension().location().toString());
        tag.putString("IedLinkBlock",id);
        player.getInventory().setChanged();
        UniversalLinkNetwork.sync(player,context.getHand(),true);
        return InteractionResult.SUCCESS;
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        if(player instanceof ServerPlayer server&&!server.isSpectator())UniversalLinkNetwork.sync(server,hand,true);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide);
    }
}
