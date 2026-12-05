package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.logging.LogUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.patryk3211.powergrid.electricity.GlobalElectricNetworks;
import org.patryk3211.powergrid.electricity.WorldNetworks;
import org.patryk3211.powergrid.electricity.sim.special.TransmissionLinePart;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.HangingWireEntity;

/** Own entity type and branch lifecycle for new IED hanging cables.
 * Legacy superclass remains the temporary NBT, interaction, tracking and thermal
 * adapter. The single live branch is still registered in PG's world graph.
 * Never convert existing saved entities merely by loading a chunk. */
public final class IedHangingCableEntity extends HangingWireEntity {
    public IedHangingCableEntity(EntityType<?> type,Level level){super(type,level);}
    static IedHangingCableEntity create(ServerLevel level,BlockWireEndpoint a,BlockWireEndpoint b,ItemStack item){
        if(!(item.getItem() instanceof IndustrialCableItem)||item.isEmpty())
            throw new IllegalArgumentException("IED cable item required");
        var entity=new IedHangingCableEntity(IedCableEntities.HANGING.get(),level);
        entity.setItem(item.getItem(),item.getCount());
        entity.setEndpoint1(a);entity.setEndpoint2(b);
        entity.refreshTerminalPositions();
        entity.setXRot(0);entity.setOldPosAndRot();entity.reapplyPosition();
        if(entity.getWireEntry().colorable())entity.setColor(0x413c31);
        return entity;
    }
    private void changed(){if(level() instanceof ServerLevel level)WorldTopologyRuntime.changed(level);}
    @Override public void makeWire(){
        dropWire();
        var a=getEndpoint1();var b=getEndpoint2();
        if(a==null||b==null||!a.isValid(level())||!b.isValid(level()))return;
        try{
            setWire(GlobalElectricNetworks.makeConnection(level(),a,b,this,new WorldNetworks.SimpleId(getUUID())));
            changed();
        }catch(RuntimeException ex){
            LogUtils.getLogger().error("Failed to bind IED cable "+getUUID(),ex);
            kill();
        }
    }
    @Override public void dropWire(){
        var wire=getWire();
        if(wire!=null){wire.remove();setWire(null);changed();}
    }
    @Override public void unloaded(){
        // Chunk eviction is not cable destruction. Preserve saved line ownership.
        if(getWire() instanceof TransmissionLinePart part){
            var reason=getRemovalReason();
            if(reason!=null&&reason.shouldDestroy())dropWire();
            else {part.unload();setWire(null);}
        }else dropWire();
    }
    @Override public void endpointRemoved(org.patryk3211.powergrid.electricity.wire.IWireEndpoint endpoint){
        if(endpoint.equals(getEndpoint1())||endpoint.equals(getEndpoint2()))kill();
    }
}
