package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The instrument item, network and client renderer never link to PG classes. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class DM300Backend {
    interface Legacy {
        boolean selectClamp(ServerPlayer p,ItemStack stack);
        boolean selectProbe(ServerPlayer p,ItemStack stack,BlockPos pos,Vec3 hit);
        Vec3 leadPoint(Level level,BlockPos pos,int terminal);
        void invalidate(ServerPlayer p);
    }
    private static volatile Legacy legacy;
    private DM300Backend(){}
    static void install(Legacy backend){
        if(legacy!=null)throw new IllegalStateException("DM300 legacy adapter already installed");
        legacy=java.util.Objects.requireNonNull(backend);
    }
    static boolean selectClamp(ServerPlayer p,ItemStack stack){
        if(NativeAuthorityRuntime.durableOwns(p.level()))return NativeDM300Runtime.selectClamp(p,stack);
        var adapter=legacy;return adapter!=null&&adapter.selectClamp(p,stack);
    }
    static boolean selectLegacyProbe(ServerPlayer p,ItemStack stack,BlockPos pos,Vec3 hit){
        var adapter=legacy;return adapter!=null&&adapter.selectProbe(p,stack,pos,hit);
    }
    static Vec3 legacyLeadPoint(Level level,BlockPos pos,int id){
        var adapter=legacy;return adapter==null?null:adapter.leadPoint(level,pos,id);
    }
    static void invalidate(ServerPlayer p){
        var adapter=legacy;if(adapter!=null)adapter.invalidate(p);
        else NativeDM300Runtime.release(p.getUUID());
    }
    // With PG present its original subscriber retains responsibility for both
    // branches; without PG only these native callbacks are registered.
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
        if(legacy==null&&e.phase==TickEvent.Phase.END&&e.player instanceof ServerPlayer p)NativeDM300Runtime.tick(p);
    }
    @SubscribeEvent public static void entityClick(PlayerInteractEvent.EntityInteract e){
        if(legacy==null&&e.getEntity() instanceof ServerPlayer p&&e.getItemStack().getItem() instanceof DM300Item
            &&e.getTarget() instanceof NativeHangingCableEntity cable&&NativeDM300Runtime.selectClamp(p,e.getItemStack(),cable)){
            e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);e.setCanceled(true);
        }
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){if(legacy==null)NativeDM300Runtime.release(e.getEntity().getUUID());}
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e){if(legacy==null)NativeDM300Runtime.release(e.getEntity().getUUID());}
}
