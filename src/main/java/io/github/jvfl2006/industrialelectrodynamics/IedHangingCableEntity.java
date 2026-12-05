package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.logging.LogUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.IEntityAdditionalSpawnData;
import net.minecraftforge.network.NetworkHooks;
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
public final class IedHangingCableEntity extends HangingWireEntity implements IEntityAdditionalSpawnData,CableFrameReceiver {
    // Only the explicitly installed PG compatibility adapter initializes this
    // registry entry. Preserve the original old-save entity ID.
    static final net.minecraftforge.registries.RegistryObject<EntityType<IedHangingCableEntity>> HANGING=IedCableEntities.TYPES.register("hanging_cable",
        ()->EntityType.Builder.<IedHangingCableEntity>of(IedHangingCableEntity::new,net.minecraft.world.entity.MobCategory.MISC)
            .sized(.6f,1.8f).clientTrackingRange(8).updateInterval(3)
            .build(IndustrialElectrodynamics.MOD_ID+":hanging_cable"));
    static void installRegistration(){}
    private long outgoingRevision;
    private long receivedRevision=-1;
    public IedHangingCableEntity(EntityType<?> type,Level level){super(type,level);}
    static IedHangingCableEntity create(ServerLevel level,BlockWireEndpoint a,BlockWireEndpoint b,ItemStack item){
        if(!(item.getItem() instanceof IndustrialCableItem)||item.isEmpty())
            throw new IllegalArgumentException("IED cable item required");
        var entity=new IedHangingCableEntity(HANGING.get(),level);
        entity.setItem(item.getItem(),item.getCount());
        entity.setEndpoint1(a);entity.setEndpoint2(b);
        entity.refreshTerminalPositions();
        entity.setXRot(0);entity.setOldPosAndRot();entity.reapplyPosition();
        if(entity.getWireEntry().colorable())entity.setColor(0x413c31);
        return entity;
    }
    private static CableSavedState.Endpoint savedEndpoint(org.patryk3211.powergrid.electricity.wire.IWireEndpoint endpoint){
        if(!(endpoint instanceof BlockWireEndpoint block))throw new IllegalStateException("unsupported IED hanging endpoint");
        return new CableSavedState.Endpoint(block.getPos(),block.getTerminal());
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag){
        var state=new CableSavedState(savedEndpoint(getEndpoint1()),savedEndpoint(getEndpoint2()),
            BuiltInRegistries.ITEM.getKey(getItem()),getWireCount(),getColor(),getTemperature(),
            Math.max(0,(int)entityData.get(OVERHEAT_TICKS)),IndustrialCableRuntime.failed(this),
            getPersistentData().getBoolean(IndustrialCableRuntime.CONDUCTOR_FAILED),blockPosition(),terminalPos1,terminalPos2);
        tag.put(CableSavedState.KEY,state.write());
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag){
        // Read worlds created by earlier consolidation previews unchanged.
        if(!tag.contains(CableSavedState.KEY)){super.readAdditionalSaveData(tag);return;}
        var state=CableSavedState.read(tag.getCompound(CableSavedState.KEY));
        if(!level().isClientSide)state=state.relocate(blockPosition());
        var item=BuiltInRegistries.ITEM.get(state.item());
        if(!(item instanceof IndustrialCableItem))throw new IllegalArgumentException("unknown IED cable material "+state.item());
        setItem(item,state.count());setColor(state.color());
        entityData.set(TEMPERATURE,state.temperature());entityData.set(OVERHEAT_TICKS,(byte)state.overheatTicks());
        getPersistentData().putBoolean(IndustrialCableRuntime.FAILED,state.insulationFailed());
        getPersistentData().putBoolean(IndustrialCableRuntime.CONDUCTOR_FAILED,state.conductorFailed());
        terminalPos1=state.pointA();terminalPos2=state.pointB();
        var a=new BlockWireEndpoint(state.a().pos(),state.a().terminal());
        var b=new BlockWireEndpoint(state.b().pos(),state.b().terminal());
        if(!a.equals(getEndpoint1()))setEndpoint1(a);
        if(!b.equals(getEndpoint2()))setEndpoint2(b);
        if(!level().isClientSide&&a.isValid(level())&&b.isValid(level()))refreshTerminalPositions();
        else if(terminalPos1!=null&&terminalPos2!=null)updateCurveParams();
    }
    private CableEntityFrame frame(){
        var tag=new CompoundTag();addAdditionalSaveData(tag);
        return new CableEntityFrame(outgoingRevision,tag,terminalPos1,terminalPos2);
    }
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket(){
        return NetworkHooks.getEntitySpawningPacket(this);
    }
    @Override public void writeSpawnData(FriendlyByteBuf buffer){buffer.writeNbt(frame().write());}
    @Override public void readSpawnData(FriendlyByteBuf buffer){acceptFrame(CableEntityFrame.read(buffer.readNbt()));}
    @Override public void sendExtraData(){
        if(level() instanceof ServerLevel&&!isRemoved()&&isAddedToWorld()){
            outgoingRevision=Math.incrementExact(outgoingRevision);
            CableEntityNetwork.send(this,frame());
        }
    }
    @Override public void acceptFrame(CableEntityFrame frame){
        if(!level().isClientSide||!frame.newerThan(receivedRevision))return;
        // Apply the native state and authoritative terminal positions; older
        // preview frames remain readable through the compatibility decoder.
        readAdditionalSaveData(frame.state());
        if(frame.a()!=null){terminalPos1=frame.a();terminalPos2=frame.b();updateCurveParams();}
        receivedRevision=frame.revision();
    }
    @Override public void refreshTerminalPositions(){
        var world=level();
        if(world==null||world.isClientSide||getEndpoint1()==null||getEndpoint2()==null)return;
        terminalPos1=getEndpoint1().getExactPosition(world);
        terminalPos2=getEndpoint2().getExactPosition(world);
        var facing=terminalPos2.subtract(terminalPos1).cross(new Vec3(0,1,0));
        setPos((terminalPos1.x+terminalPos2.x)*.5,terminalPos1.y,(terminalPos1.z+terminalPos2.z)*.5);
        setYRot((float)(Math.atan2(facing.x,-facing.z)*180/Math.PI));
        updateCurveParams();
        sendExtraData();
        changed();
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
    @Override public net.minecraft.world.InteractionResult interact(net.minecraft.world.entity.player.Player player,net.minecraft.world.InteractionHand hand){
        var stack=player.getItemInHand(hand);
        boolean correct=stack.is(org.patryk3211.powergrid.collections.ModdedTags.Item.WIRE_CUTTERS.tag);
        boolean bad=stack.is(org.patryk3211.powergrid.collections.ModdedTags.Item.BAD_WIRE_CUTTERS.tag);
        if(correct||bad){
            if(!level().isClientSide&&!isRemoved()){
                float threshold=org.patryk3211.powergrid.collections.ModdedConfigs.server().electricity.wireCutDamageCurrentThreshold.getF();
                var result=io.github.jvfl2006.industrialelectrodynamics.physics.CableCut.calculate(getWireCount(),current(),threshold,correct);
                org.patryk3211.powergrid.collections.ModdedSoundEvents.WIRE_CUT.playAt(level(),position(),.75f,1.25f,false);
                if(!correct&&!org.patryk3211.powergrid.collections.ModdedAdvancements.WIRE_CUT.isAlreadyAwardedTo(player))
                    org.patryk3211.powergrid.collections.ModdedAdvancements.WIRE_CUT.awardTo(player);
                if(result.damage()>0)
                    player.hurt(org.patryk3211.powergrid.collections.ModdedDamageTypes.LIVE_WIRE_CUTTING.simpleDamageSource(level()),result.damage());
                itemCount=result.recovered();
                kill();
                changed();
            }
            return net.minecraft.world.InteractionResult.SUCCESS;
        }
        if(stack.getItem() instanceof net.minecraft.world.item.DyeItem dye&&getWireEntry()!=null&&getWireEntry().colorable()){
            if(!level().isClientSide&&!isRemoved()){
                setColor(dye.getDyeColor());sendExtraData();changed();
            }
            return net.minecraft.world.InteractionResult.SUCCESS;
        }
        // Existing PG instrument and debug interactions still need their adapter.
        return super.interact(player,hand);
    }
    @Override public void endpointRemoved(org.patryk3211.powergrid.electricity.wire.IWireEndpoint endpoint){
        if(endpoint.equals(getEndpoint1())||endpoint.equals(getEndpoint2()))kill();
    }
}
