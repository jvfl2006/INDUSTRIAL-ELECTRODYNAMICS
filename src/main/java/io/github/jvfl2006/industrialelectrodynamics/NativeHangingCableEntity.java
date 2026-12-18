package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.IEntityAdditionalSpawnData;
import net.minecraftforge.network.NetworkHooks;
import io.github.jvfl2006.industrialelectrodynamics.visual.CableVisual;
import io.github.jvfl2006.industrialelectrodynamics.visual.CableCurve;
import java.util.OptionalDouble;

/** Vanilla entity, not a solver edge. The persistent IED graph owns current,
 * resistance, heat and survival. No legacy entity, endpoint or network types.
 * This additive entity is intentionally not spawned by compatibility placement. */
public final class NativeHangingCableEntity extends Entity implements IEntityAdditionalSpawnData,CableFrameReceiver {
    private static final String KEY="IEDNativeCableView", CUT_SELECTION="IEDNativeCutSelection";
    private NativeCableViewState state;
    private NativeCableViewOwner owner;
    private NativeCableViewOwner.Lease lease;
    private long revision,received=-1;
    private CompoundTag rejected;
    private boolean pendingProjection,restoredPendingProjection;
    void reserveProjection(){pendingProjection=true;}
    void acceptProjection(){pendingProjection=false;restoredPendingProjection=false;}
    boolean restoredPendingProjection(){return restoredPendingProjection;}
    private static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> CUTTERS=toolTag("powergrid","wire_cutters"),BAD_CUTTERS=toolTag("powergrid","bad_wire_cutters"),IED_CUTTERS=toolTag("industrialelectrodynamics","wire_cutters");
    private static net.minecraft.tags.TagKey<net.minecraft.world.item.Item> toolTag(String namespace,String name){return net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,new net.minecraft.resources.ResourceLocation(namespace,name));}
    public NativeHangingCableEntity(EntityType<?> type,Level level){super(type,level);noPhysics=true;setNoGravity(true);}
    static NativeHangingCableEntity create(Level level,NativeCableViewState state){
        var e=new NativeHangingCableEntity(IedCableEntities.NATIVE_HANGING.get(),level);
        e.setUUID(state.id());e.apply(state);return e;
    }
    boolean attached(){return owner!=null&&owner.owns(lease);}
    boolean awaitingAttachment(){return (!pendingProjection||restoredPendingProjection)&&owner==null&&lease==null&&state!=null&&!isRemoved();}
    void attach(NativeCableViewOwner authority){
        if(level().isClientSide||state==null||lease!=null||isRemoved())throw new IllegalStateException("invalid native cable attachment");
        var next=authority.attach(state);owner=authority;lease=next;
        apply(authority.snapshot(next).orElseThrow());
    }
    private void apply(NativeCableViewState next){
        if(!getUUID().equals(next.id()))throw new IllegalArgumentException("entity UUID mismatch");
        state=next;var v=next.visual();
        setPos((v.a().x+v.b().x)*.5,v.a().y,(v.a().z+v.b().z)*.5);
        var facing=v.b().subtract(v.a()).cross(new Vec3(0,1,0));
        setYRot((float)(Math.atan2(facing.x,-facing.z)*180/Math.PI));
        final AABB[] bounds={new AABB(v.a(),v.b())};
        for(var column:v.mesh(.5).columns().values())for(var segment:column)bounds[0]=bounds[0].minmax(new AABB(segment.a(),segment.b()));
        setBoundingBox(bounds[0].inflate(Math.max(.1,v.thickness())));
    }
    public CableVisual visual(){return state==null||state.physical().thermal().conductorFailed()?null:state.visual();}
    public float temperature(){return state==null?20:state.installation().temperature();}
    public OptionalDouble measuredCurrent(){return owner==null?OptionalDouble.empty():owner.current(lease);}
    @Override protected void defineSynchedData(){}
    // Vanilla picks the full entity AABB. The IED client performs mesh picking instead.
    @Override public boolean isPickable(){return false;}
    @Override public boolean isPushable(){return false;}
    @Override public PushReaction getPistonPushReaction(){return PushReaction.IGNORE;}
    @Override public net.minecraft.world.InteractionResult interact(net.minecraft.world.entity.player.Player player,net.minecraft.world.InteractionHand hand){
        if(pendingProjection||state==null||player.isSpectator())return net.minecraft.world.InteractionResult.PASS;
        if(!level().isClientSide){
            if(!(level() instanceof net.minecraft.server.level.ServerLevel server)||player.level()!=server||!player.getAbilities().mayBuild||!server.mayInteract(player,state.installation().a().pos())||!server.mayInteract(player,state.installation().b().pos())||!withinInteractionRange(player))return net.minecraft.world.InteractionResult.FAIL;
        }
        if(!level().isClientSide&&owner!=null&&owner.busy(lease))return net.minecraft.world.InteractionResult.FAIL;
        var stack=player.getItemInHand(hand);var item=stack.getItem();
        if(state.visual().routed()){
            boolean spool=true;try{NativeCableMaterial.fromItem(BuiltInRegistries.ITEM.getKey(item));}catch(IllegalArgumentException ex){spool=false;}
            if(spool){
                if(level().isClientSide)return net.minecraft.world.InteractionResult.SUCCESS;
                if(!attached()||!BuiltInRegistries.ITEM.getKey(item).equals(state.installation().item()))return net.minecraft.world.InteractionResult.FAIL;
                var hit=routeHit(player);if(hit==null)return net.minecraft.world.InteractionResult.FAIL;
                var server=(net.minecraft.server.level.ServerLevel)level();
                if(!server.mayInteract(player,net.minecraft.core.BlockPos.containing(hit.point())))return net.minecraft.world.InteractionResult.FAIL;
                var install=state.installation();var path=state.visual().route();CableSavedState.Endpoint endpoint=null;
                if(install.a().junction()!=null&&hit.point().distanceToSqr(path.get(0))<.04)endpoint=install.a();
                else if(install.b().junction()!=null&&hit.point().distanceToSqr(path.get(path.size()-1))<.04)endpoint=install.b();
                else {
                    if(player.isShiftKeyDown()&&stack.getTagElement(NativeCablePlacement.KEY)==null)return net.minecraft.world.InteractionResult.FAIL;
                    if(!routeEditable(server,player,path)||!NativeCablePlacement.preflightNewJunction(server,player,stack,hit.point()))return net.minecraft.world.InteractionResult.FAIL;
                    try{
                        var split=NativeCableSplit.prepare(owner.snapshot(lease).orElseThrow(),hit.segment(),hit.fraction());
                        var nextEndpoint=NativeCableJunction.endpoint(split.junction);
                        return NativeAuthorityRuntime.queueNativeSplit(server,this,owner,lease,split,error->{
                            if(error!=null){player.displayClientMessage(net.minecraft.network.chat.Component.literal("IED: "+error.getMessage()),true);return;}
                            if(player.level()==server&&player.getItemInHand(hand)==stack&&!stack.isEmpty()&&server.mayInteract(player,nextEndpoint.pos()))
                                NativeCablePlacement.useJunction(server,player,stack,nextEndpoint);
                        })?net.minecraft.world.InteractionResult.SUCCESS:net.minecraft.world.InteractionResult.FAIL;
                    }
                    catch(IllegalArgumentException|IllegalStateException ex){return net.minecraft.world.InteractionResult.FAIL;}
                }
                if(player.isShiftKeyDown()&&stack.getTagElement(NativeCablePlacement.KEY)==null){
                    var data=NativeAuthorityRuntime.durable(server);
                    if(data==null||!data.healthy())return net.minecraft.world.InteractionResult.FAIL;
                    try{
                        var incident=data.grid().incidentCables(endpoint.junction());
                        if(incident.size()==2){
                            var otherId=incident.stream().map(c->c.id()).filter(id->!id.equals(getUUID())).findFirst().orElseThrow();
                            if(!(server.getEntity(otherId) instanceof NativeHangingCableEntity other)||!other.attached()||other.owner!=owner)return net.minecraft.world.InteractionResult.FAIL;
                            var first=owner.snapshot(lease).orElseThrow();var second=owner.snapshot(other.lease).orElseThrow();
                            var plan=NativeCableSplit.merge(first,second,endpoint);
                            if(!routeEditable(server,player,plan.merged().visual().route())||
                                !server.mayInteract(player,plan.merged().installation().a().pos())||
                                !server.mayInteract(player,plan.merged().installation().b().pos()))return net.minecraft.world.InteractionResult.FAIL;
                            return NativeAuthorityRuntime.queueNativeMerge(server,this,other,owner,lease,other.lease,plan,error->{if(error!=null)player.displayClientMessage(net.minecraft.network.chat.Component.literal("IED: "+error.getMessage()),true);})
                                ?net.minecraft.world.InteractionResult.SUCCESS:net.minecraft.world.InteractionResult.FAIL;
                        }
                    }catch(IllegalArgumentException|IllegalStateException|java.util.NoSuchElementException ex){return net.minecraft.world.InteractionResult.FAIL;}
                }
                return NativeCablePlacement.useJunction(server,player,stack,endpoint);
            }
        }
        boolean correct=stack.is(CUTTERS)||stack.is(IED_CUTTERS),bad=stack.is(BAD_CUTTERS)||stack.is(net.minecraft.world.item.Items.SHEARS);
        if(correct||bad){
            if(level().isClientSide)return net.minecraft.world.InteractionResult.SUCCESS;
            if(owner==null||!owner.owns(lease))return net.minecraft.world.InteractionResult.FAIL;
            if(correct&&state.visual().routed()&&!player.isShiftKeyDown())return selectCut(player,hand,stack);
            stack.removeTagKey(CUT_SELECTION);
            var server=(net.minecraft.server.level.ServerLevel)level();var authority=NativeAuthorityRuntime.durable(server);
            if(authority==null)return net.minecraft.world.InteractionResult.FAIL;
            boolean creative=player.isCreative();
            if(!owner.queueCut(authority,lease,correct,NativeAuthorityRuntime.wireCutThreshold(),(cut,error)->{
                if(error!=null){player.displayClientMessage(net.minecraft.network.chat.Component.literal("IED: "+error.getMessage()),true);return;}
                var result=cut.result();var dropped=BuiltInRegistries.ITEM.get(cut.item());
                if(!creative&&result.recovered()>0){
                    var ticket=NativeInventoryJournal.create(server,player,authority,java.util.List.of(),java.util.List.of(NativeInventoryJournal.Material.of(dropped,result.recovered())));
                    NativeInventoryJournal.reserve(player,authority,ticket);NativeInventoryJournal.complete(authority,ticket,null);
                }
                if(result.damage()>0&&!creative&&player.level()==server)player.hurt(ElectricalDamage.source(server,ElectricalDamage.SHOCK),result.damage());
                if(!creative&&player.getItemInHand(hand)==stack&&stack.isDamageableItem())stack.hurtAndBreak(1,player,p->p.broadcastBreakEvent(hand));
                server.playSound(null,blockPosition(),net.minecraft.sounds.SoundEvents.SHEEP_SHEAR,net.minecraft.sounds.SoundSource.PLAYERS,.7f,1f);
                discard();
            }))return net.minecraft.world.InteractionResult.FAIL;
            return net.minecraft.world.InteractionResult.SUCCESS;
        }
        if(item instanceof net.minecraft.world.item.DyeItem dye&&state.physical().thermal().profile().insulated&&!state.physical().thermal().insulationFailed()){
            if(level().isClientSide)return net.minecraft.world.InteractionResult.SUCCESS;
            if(owner==null||!owner.owns(lease))return net.minecraft.world.InteractionResult.FAIL;
            var rgb=dye.getDyeColor().getTextureDiffuseColors();int color=((int)(rgb[0]*255)<<16)|((int)(rgb[1]*255)<<8)|(int)(rgb[2]*255);
            var authority=NativeAuthorityRuntime.durable((net.minecraft.server.level.ServerLevel)level());var cableOwner=owner;var cableLease=lease;
            if(authority!=null&&owner.queueRecolor(authority,lease,color,error->{
                if(error!=null){player.displayClientMessage(net.minecraft.network.chat.Component.literal("IED: "+error.getMessage()),true);return;}
                if(!isRemoved())cableOwner.snapshot(cableLease).ifPresent(next->{apply(next);sendFrame();});
            }))return net.minecraft.world.InteractionResult.SUCCESS;
        }
        return net.minecraft.world.InteractionResult.PASS;
    }
    private net.minecraft.world.InteractionResult selectCut(net.minecraft.world.entity.player.Player player,net.minecraft.world.InteractionHand hand,ItemStack stack){
        var server=(net.minecraft.server.level.ServerLevel)level();var data=NativeAuthorityRuntime.durable(server);var hit=routeHit(player);
        if(data==null||!data.healthy()||hit==null||hit.fraction()<=0||hit.fraction()>=1||!server.mayInteract(player,net.minecraft.core.BlockPos.containing(hit.point())))return net.minecraft.world.InteractionResult.FAIL;
        var old=stack.getTagElement(CUT_SELECTION);
        if(old==null||!old.hasUUID("Cable")||!old.hasUUID("Generation")||!old.hasUUID("Actor")||!old.getUUID("Cable").equals(getUUID())||!old.getUUID("Generation").equals(data.generation())||!old.getUUID("Actor").equals(player.getUUID())||!old.getString("Dimension").equals(server.dimension().location().toString())){
            var mark=stack.getOrCreateTagElement(CUT_SELECTION);mark.putUUID("Cable",getUUID());mark.putUUID("Generation",data.generation());mark.putUUID("Actor",player.getUUID());mark.putString("Dimension",server.dimension().location().toString());mark.putInt("Segment",hit.segment());mark.putDouble("Fraction",hit.fraction());
            return net.minecraft.world.InteractionResult.SUCCESS;
        }
        stack.removeTagKey(CUT_SELECTION);
        try{
            var path=state.visual().route();int segment=old.getInt("Segment");double fraction=old.getDouble("Fraction");
            if(segment<0||segment>=path.size()-1||!Double.isFinite(fraction)||fraction<=0||fraction>=1)return net.minecraft.world.InteractionResult.FAIL;
            var first=path.get(segment).lerp(path.get(segment+1),fraction);
            if(!NativeLoadedWorld.loaded(server,net.minecraft.core.BlockPos.containing(first))||!server.mayInteract(player,net.minecraft.core.BlockPos.containing(first)))return net.minecraft.world.InteractionResult.FAIL;
            var amps=owner.current(lease);if(amps.isEmpty())return net.minecraft.world.InteractionResult.FAIL;
            var plan=NativeCableSplit.cut(owner.snapshot(lease).orElseThrow(),segment,fraction,hit.segment(),hit.fraction());
            // Require permission and loaded chunks along the route, not only at its ends.
            if(!routeEditable(server,player,path))return net.minecraft.world.InteractionResult.FAIL;
            boolean creative=player.isCreative();
            if(!NativeAuthorityRuntime.queueNativeSegment(server,this,owner,lease,plan,(current,error)->{
                if(error!=null){player.displayClientMessage(net.minecraft.network.chat.Component.literal("IED: "+error.getMessage()),true);return;}
                var result=io.github.jvfl2006.industrialelectrodynamics.physics.CableCut.calculate(plan.recovered(),current,NativeAuthorityRuntime.wireCutThreshold(),true);
                if(!creative){
                    var dropped=BuiltInRegistries.ITEM.get(plan.original().installation().item());
                    if(result.recovered()>0){
                        var ticket=NativeInventoryJournal.create(server,player,data,java.util.List.of(),java.util.List.of(NativeInventoryJournal.Material.of(dropped,result.recovered())));
                        NativeInventoryJournal.reserve(player,data,ticket);NativeInventoryJournal.complete(data,ticket,null);
                    }
                    if(result.damage()>0&&player.level()==server)player.hurt(ElectricalDamage.source(server,ElectricalDamage.SHOCK),result.damage());
                    if(player.getItemInHand(hand)==stack&&stack.isDamageableItem())stack.hurtAndBreak(1,player,p->p.broadcastBreakEvent(hand));
                }
                server.playSound(null,player.blockPosition(),net.minecraft.sounds.SoundEvents.SHEEP_SHEAR,net.minecraft.sounds.SoundSource.PLAYERS,.7f,1f);
            }))return net.minecraft.world.InteractionResult.FAIL;
            return net.minecraft.world.InteractionResult.SUCCESS;
        }catch(IllegalArgumentException|IllegalStateException ex){return net.minecraft.world.InteractionResult.FAIL;}
    }
    private static boolean routeEditable(net.minecraft.server.level.ServerLevel server,net.minecraft.world.entity.player.Player player,java.util.List<Vec3> path){
        double length=NativeCableRoute.length(path);
        if(!Double.isFinite(length)||length<=0||length>512)return false;
        for(int i=0;i+1<path.size();i++){
            var a=path.get(i);var b=path.get(i+1);int steps=Math.max(1,(int)Math.ceil(a.distanceTo(b)*32));
            for(int k=0;k<=steps;k++){
                var pos=net.minecraft.core.BlockPos.containing(a.lerp(b,k/(double)steps));
                if(!NativeLoadedWorld.loaded(server,pos)||!server.mayInteract(player,pos))return false;
            }
        }
        return true;
    }
    private record RouteHit(int segment,double fraction,Vec3 point){}
    private RouteHit routeHit(net.minecraft.world.entity.player.Player player){
        var eye=player.getEyePosition();var end=eye.add(player.getViewVector(1).scale(8));
        var obstacle=player.pick(8,1,false);if(obstacle.getType()!=net.minecraft.world.phys.HitResult.Type.MISS)end=obstacle.getLocation();
        var hit=io.github.jvfl2006.industrialelectrodynamics.visual.CableRaycast.pick(state.visual(),eye,end,false);
        if(hit.isEmpty())return null;
        var route=state.visual().route();RouteHit result=null;double best=Double.POSITIVE_INFINITY;
        for(int i=0;i+1<route.size();i++){
            var a=route.get(i);var b=route.get(i+1);var delta=b.subtract(a);
            double t=Math.max(0,Math.min(1,hit.get().point().subtract(a).dot(delta)/delta.lengthSqr()));
            var q=a.lerp(b,t);double distance=hit.get().point().distanceToSqr(q);
            if(distance<best){best=distance;result=new RouteHit(i,t,q);}
        }
        return result;
    }
    NativeCableSplit.Merge mergeWith(NativeHangingCableEntity other,CableSavedState.Endpoint endpoint){
        if(!(level() instanceof net.minecraft.server.level.ServerLevel server)||!attached()||other.level()!=server||!other.attached()||other.owner!=owner)throw new IllegalStateException("unattached merge");
        var plan=NativeCableSplit.merge(owner.snapshot(lease).orElseThrow(),owner.snapshot(other.lease).orElseThrow(),endpoint);
        if(!NativeAuthorityRuntime.mergeNativeCables(server,this,other,owner,lease,other.lease,plan))throw new IllegalStateException("merge rejected");
        return plan;
    }
    NativeCableSplit splitAt(int segment,double fraction){
        if(!(level() instanceof net.minecraft.server.level.ServerLevel server)||!attached())throw new IllegalStateException("unattached route");
        var plan=NativeCableSplit.prepare(owner.snapshot(lease).orElseThrow(),segment,fraction);
        if(!NativeAuthorityRuntime.splitNativeCable(server,this,owner,lease,plan))throw new IllegalStateException("split rejected");
        return plan;
    }
    private boolean withinInteractionRange(net.minecraft.world.entity.player.Player player){
        var v=state.visual();var eye=player.getEyePosition();final double[] nearest={Double.POSITIVE_INFINITY};
        for(var column:v.mesh(.5).columns().values())for(var segment:column){var a=segment.a();var b=segment.b();var d=b.subtract(a);double len=d.lengthSqr();double t=len==0?0:Math.max(0,Math.min(1,eye.subtract(a).dot(d)/len));nearest[0]=Math.min(nearest[0],eye.distanceToSqr(a.add(d.scale(t))));}
        return nearest[0]<=64;
    }
    @Override public ItemStack getPickResult(){return state==null?ItemStack.EMPTY:new ItemStack(BuiltInRegistries.ITEM.get(state.installation().item()));}
    @Override public void tick(){
        super.tick();
        if(pendingProjection&&!restoredPendingProjection)return;
        if(owner!=null&&!owner.available()){owner=null;lease=null;return;}
        if(level() instanceof net.minecraft.server.level.ServerLevel l&&awaitingAttachment())NativeAuthorityRuntime.bindNativeCable(l,this);
        if(level().isClientSide||owner==null||state==null)return;
        if(!owner.owns(lease)){discard();return;}
        var snapshot=owner.snapshot(lease);
        if(snapshot.isEmpty()){discard();return;}
        var next=snapshot.get();
        if(!next.equals(state)){
            boolean immediate=!next.visual().equals(state.visual())||next.physical().thermal().conductorFailed()!=state.physical().thermal().conductorFailed()||next.physical().thermal().insulationFailed()!=state.physical().thermal().insulationFailed();
            if(!next.visual().equals(state.visual()))apply(next);else state=next;
            if(immediate||tickCount%5==0)sendFrame();
        }
        // The graph already opened a failed conductor. Never heat it again here.
        if(next.physical().thermal().conductorFailed())discard();
    }
    private void releaseView(RemovalReason reason){
        if(owner!=null&&owner.owns(lease)){
            // Chunk eviction only releases the visual lease, never the edge.
            if(reason!=null&&reason.shouldDestroy()&&level() instanceof net.minecraft.server.level.ServerLevel server){
                var authority=NativeAuthorityRuntime.durable(server);
                if(authority!=null&&authority.healthy()){
                    if(!owner.queueEntityRemoval(authority,lease))authority.fail("cable destruction mailbox unavailable");
                }else owner.detach(lease);
            }else owner.detach(lease);
        }
        owner=null;lease=null;
    }
    // PersistentEntitySectionManager may call setRemoved directly, bypassing
    // Entity.remove(). Forge's actual leave event covers that eviction path.
    void leftLevel(){releaseView(getRemovalReason());}
    @Override public void remove(RemovalReason reason){
        releaseView(reason);
        super.remove(reason);
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag){
        if(state!=null)tag.put(KEY,state.write());else if(rejected!=null)tag.put(KEY,rejected.copy());
        if(pendingProjection)tag.putBoolean("IEDPendingProjection",true);
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag){
        if(!tag.contains(KEY,10))return;
        var n=tag.getCompound(KEY);
        try{apply(NativeCableViewState.read(n));rejected=null;pendingProjection=tag.getBoolean("IEDPendingProjection");restoredPendingProjection=pendingProjection;}
        catch(RuntimeException ex){rejected=n.copy();state=null;if(!level().isClientSide)com.mojang.logging.LogUtils.getLogger().error("Rejected saved native cable view "+getUUID(),ex);}
    }
    private CableEntityFrame frame(){
        var tag=new CompoundTag();addAdditionalSaveData(tag);var v=state==null?null:state.visual();
        return new CableEntityFrame(revision,tag,v==null?null:v.a(),v==null?null:v.b());
    }
    private void sendFrame(){
        if(!isAddedToWorld()||isRemoved())return;
        revision=Math.incrementExact(revision);CableEntityNetwork.send(this,frame());
    }
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket(){return NetworkHooks.getEntitySpawningPacket(this);}
    @Override public void writeSpawnData(FriendlyByteBuf b){b.writeNbt(frame().write());}
    @Override public void readSpawnData(FriendlyByteBuf b){acceptFrame(CableEntityFrame.read(b.readNbt()));}
    @Override public void acceptFrame(CableEntityFrame frame){
        if(!level().isClientSide||!frame.newerThan(received))return;
        readAdditionalSaveData(frame.state());received=frame.revision();
    }
}
