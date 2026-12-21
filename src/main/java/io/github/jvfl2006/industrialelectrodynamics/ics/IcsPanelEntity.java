package io.github.jvfl2006.industrialelectrodynamics.ics;

import io.github.jvfl2006.industrialelectrodynamics.LabRegistry;
import io.github.jvfl2006.industrialelectrodynamics.base.IedBaseBlockEntity;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A real persistent physical instrument. Link metadata is owned by the server;
 * the data bus is transient and read-only. Merely looking at a monitor never
 * causes chunks or foreign machines to be loaded.
 */
public final class IcsPanelEntity extends IedBaseBlockEntity {
    private UUID identity = UUID.randomUUID();
    private final IcsAccessList access=new IcsAccessList();
    public void claim(ServerPlayer player) {
        if(player==null || level==null || level.isClientSide || access.owner()!=null)return;
        access.claim(player.getUUID());
        notifyUpdate();
    }
    public boolean canEdit(ServerPlayer player){
        return player!=null&&access.canEdit(player.getUUID(),player.hasPermissions(2));
    }
    public boolean canOperate(ServerPlayer player){
        return player!=null&&access.canOperate(player.getUUID(),player.hasPermissions(2));
    }
    public boolean canManage(ServerPlayer player){
        return player!=null&&access.manages(player.getUUID(),player.hasPermissions(2));
    }
    private void showAccess(CompoundTag out){
        out.putBoolean("ownerAssigned",access.owner()!=null);
        if(access.owner()!=null)out.putUUID("accessOwner",access.owner());
        var list=new ListTag();
        for(var e:access.delegates().entrySet()){
            var t=new CompoundTag();
            t.putUUID("user",e.getKey());
            t.putString("role",e.getValue().name());
            list.add(t);
        }
        out.put("accessDelegates",list);
    }
    private BlockPos target;
    private String metric = "rpm";
    private String radioChannel="";
    private String virtualChannel="";
    private UUID virtualOwner;
    private boolean virtualInstrument(){return virtualOwner!=null&&!virtualChannel.isEmpty();}

    /** Server-side tool binding; supports independent monitor variants without modifying HBM. */
    public boolean bindVirtual(ServerPlayer player,String channel){
        if(!(level instanceof ServerLevel server)||player.isSpectator()||!player.getAbilities().mayBuild
                ||!level.mayInteract(player,worldPosition)||!canEdit(player)||matrixInstrument()
                ||!(getBlockState().getBlock() instanceof IcsPanelBlock block)||block.form()==IcsPanelBlock.Form.BUTTON)return false;
        int previous=redstoneOutput();
        if(channel.isEmpty()){
            if(!virtualInstrument())return false;
            virtualChannel=""; virtualOwner=null;
            target=radioInstrument()?worldPosition:null;metric=radioInstrument()?"rtty_value":"rpm";
        }else{
            if(UniversalLinkChannels.get(server).ownedEntry(player.getUUID(),channel)==null)return false;
            virtualChannel=channel;virtualOwner=player.getUUID();target=worldPosition;metric="virtual_value";
            requireCable=false;
            IcsServerTelemetry.bus(server).publish(IcsServerTelemetry.key(server,worldPosition,metric),server.getGameTime(),Double.NaN,"");
        }
        resetAlarmStates();routeState=IcsNetworkRoutes.Status.DISCONNECTED;routeCheckedAt=Long.MIN_VALUE;
        notifyUpdate();notifyRedstoneChange(previous);return true;
    }
    private final IcsMatrixState matrix=new IcsMatrixState();
    private final IcsNetworkRoutes.Status[] matrixRoutes=new IcsNetworkRoutes.Status[IcsMatrixState.CHANNELS];
    private final long[] matrixRouteTicks=new long[IcsMatrixState.CHANNELS];
    private java.util.List<MatrixReading> matrixVisual=java.util.List.of();
    public record MatrixReading(String metric,String quality,String unit,double value,boolean valid){}
    public java.util.List<MatrixReading> matrixVisual(){return matrixVisual;}
    private boolean matrixInstrument(){return getBlockState().getBlock() instanceof IcsPanelBlock block
            && block.form()==IcsPanelBlock.Form.MATRIX;}
    private void resetMatrixRoute(int index){
        matrixRoutes[index]=IcsNetworkRoutes.Status.DISCONNECTED;
        matrixRouteTicks[index]=Long.MIN_VALUE;
    }
    private void tickMatrix(ServerLevel server){
        long now=server.getGameTime();
        int slot=Math.floorMod(now+worldPosition.asLong(),IcsMatrixState.CHANNELS);
        var channel=matrix.get(slot);
        if(channel!=null){
            var target=BlockPos.of(channel.position());
            if(requireCable&&(matrixRouteTicks[slot]==Long.MIN_VALUE||now<matrixRouteTicks[slot]
                    ||now-matrixRouteTicks[slot]>=40)){
                matrixRoutes[slot]=IcsCableNetwork.route(server,worldPosition,target);
                matrixRouteTicks[slot]=now;
            }
            if(!requireCable||matrixRoutes[slot]==IcsNetworkRoutes.Status.CONNECTED){
                io.github.jvfl2006.industrialelectrodynamics.IcsNativeReadAdapter.observe(server,target);
                io.github.jvfl2006.industrialelectrodynamics.IcsForgeCapabilityAdapter.observe(server,target);
                IcsExternalTelemetryRegistry.observe(server,target);
                IcsHbmRorTelemetry.observe(server,target);
                IcsLeviathanTelemetry.observe(server,target);
                IcsHbmRbmkTelemetry.observe(server,target);
                // Every 60 ticks archive a six-tick window, one distinct matrix slot per tick.
                if((now/IcsMatrixState.CHANNELS)%10==0){
                    var key=IcsServerTelemetry.key(server,target,channel.metric());
                    IcsHistorianSavedData.open(server).record(server,key,
                            IcsServerTelemetry.bus(server).current(key,now));
                }
            }
        }
        if(now%20==Math.floorMod(worldPosition.asLong(),20))sendData();
    }
    private CompoundTag matrixPanel(){
        var result=new CompoundTag();
        result.putString("kind","ics_panel");
        result.putString("device","matrix");
        result.putUUID("token",identity);
        result.putBoolean("wiredMode",requireCable);
        showAccess(result);
        var list=new ListTag();
        for(int i=0;i<IcsMatrixState.CHANNELS;i++){
            var channel=matrix.get(i);
            var row=new CompoundTag();
            row.putInt("index",i);
            if(channel!=null){
                row.putBoolean("linked",true);
                row.putLong("target",channel.position());
                row.putInt("x",BlockPos.of(channel.position()).getX());
                row.putInt("y",BlockPos.of(channel.position()).getY());
                row.putInt("z",BlockPos.of(channel.position()).getZ());
                row.putString("metric",channel.metric());
                boolean connected=!requireCable||matrixRoutes[i]==IcsNetworkRoutes.Status.CONNECTED;
                row.putString("routeStatus",requireCable?matrixRoutes[i].name():"DIRECT");
                if(connected&&level instanceof ServerLevel server){
                    var read=IcsServerTelemetry.bus(server).current(IcsServerTelemetry.key(server,
                            BlockPos.of(channel.position()),channel.metric()),server.getGameTime());
                    row.putString("quality",read.quality().name());
                    row.putString("unit",read.unit());
                    row.putBoolean("hasValue",read.value().isPresent());
                    if(read.value().isPresent())row.putDouble("value",read.value().getAsDouble());
                }else row.putString("quality","OFFLINE");
            }else row.putString("quality","OFFLINE");
            list.add(row);
        }
        result.put("matrix",list);
        return result;
    }
    private boolean radioInstrument(){return getBlockState().getBlock() instanceof IcsPanelBlock block
            && block.form()==IcsPanelBlock.Form.RADIO;}
    private boolean requireCable = true; // new panels use the physical data bus by default
    private boolean redstoneEnabled;
    public int redstoneOutput(){
        return redstoneEnabled && (high.active()||low.active()) ? 15 : 0;
    }
    private void notifyRedstoneChange(int previous){
        if(level!=null&&!level.isClientSide && previous!=redstoneOutput())
            level.updateNeighborsAt(worldPosition,getBlockState().getBlock());
    }
    private IcsNetworkRoutes.Status routeState=IcsNetworkRoutes.Status.DISCONNECTED;
    private long routeCheckedAt=Long.MIN_VALUE;
    private final IcsAlarmLatch high = new IcsAlarmLatch(IcsAlarmLatch.Direction.HIGH);
    private final IcsAlarmLatch low = new IcsAlarmLatch(IcsAlarmLatch.Direction.LOW);
    private DisplayState visual = new DisplayState(false,"rpm","OFFLINE","",0,false,false,false,-1,java.util.List.of());
    public record TracePoint(boolean valid,double value){}
    public record DisplayState(boolean linked,String metric,String quality,String unit,double value,
                               boolean valid,boolean highAlarm,boolean lowAlarm,long sampleTick,
                               java.util.List<TracePoint> trace) {
        public DisplayState{trace=java.util.List.copyOf(trace);}
    }
    public DisplayState displayState(){return visual;}


    public IcsPanelEntity(BlockPos position, BlockState state) {
        super(LabRegistry.ICS_PANEL_ENTITY.get(), position, state);
        for(int i=0;i<IcsMatrixState.CHANNELS;i++)resetMatrixRoute(i);
        if(state.getBlock() instanceof IcsPanelBlock block && block.form()==IcsPanelBlock.Form.RADIO){
            target=position;
            metric="rtty_value";
            requireCable=false;
        }
    }

    @Override public void tick() {
        super.tick();
        if(level instanceof ServerLevel s && matrixInstrument()){
            tickMatrix(s);
            return;
        }
        if (!(level instanceof ServerLevel server) || target == null) return;
        long now=server.getGameTime();
        if(requireCable && (routeCheckedAt==Long.MIN_VALUE || now<routeCheckedAt
                || now-routeCheckedAt>=20)){
            routeState=IcsCableNetwork.route(server,worldPosition,target);
            routeCheckedAt=now;
        }
        if(requireCable && routeState!=IcsNetworkRoutes.Status.CONNECTED){
            if(now%20==Math.floorMod(worldPosition.asLong(),20))sendData();
            return;
        }
        if(now%10==Math.floorMod(worldPosition.asLong(),10)){
            if(virtualInstrument()){
                var sample=UniversalLinkChannels.get(server).reading(virtualOwner,virtualChannel,now);
                var key=IcsServerTelemetry.key(server,worldPosition,"virtual_value");
                if(sample!=null&&sample.value().isPresent())IcsServerTelemetry.bus(server).publish(key,now,sample.value().getAsDouble(),sample.unit());
                else IcsServerTelemetry.bus(server).publish(key,now,Double.NaN,"");
            }else if(radioInstrument()){
                if(!radioChannel.isEmpty())IcsHbmRttyTelemetry.observe(server,worldPosition,radioChannel);
            }else{
                io.github.jvfl2006.industrialelectrodynamics.IcsNativeReadAdapter.observe(server,target);
                io.github.jvfl2006.industrialelectrodynamics.IcsForgeCapabilityAdapter.observe(server,target);
                IcsExternalTelemetryRegistry.observe(server,target);
                IcsHbmRorTelemetry.observe(server,target);
                IcsLeviathanTelemetry.observe(server,target);
                IcsHbmRbmkTelemetry.observe(server,target);
            }
            var reading=IcsServerTelemetry.bus(server).current(IcsServerTelemetry.key(server,target,metric),now);
            IcsHistorianSavedData.open(server).record(server,
                    IcsServerTelemetry.key(server,target,metric),reading);
            int previousPower=redstoneOutput();
            var hi=high.observe(reading,now);
            var lo=low.observe(reading,now);
            notifyRedstoneChange(previousPower);
            if(hi!=IcsAlarmLatch.Transition.NONE || lo!=IcsAlarmLatch.Transition.NONE){
                var journal=IcsAlarmJournal.open(server);
                var value=reading.quality()==IcsSignalBus.Quality.GOOD
                        ?reading.value():java.util.OptionalDouble.empty();
                if(hi!=IcsAlarmLatch.Transition.NONE)
                    journal.record(server,identity,worldPosition,target,metric,IcsAlarmLatch.Direction.HIGH,
                            hi==IcsAlarmLatch.Transition.ACTIVATED?IcsEventLedger.Kind.ACTIVATED:IcsEventLedger.Kind.CLEARED,value);
                if(lo!=IcsAlarmLatch.Transition.NONE)
                    journal.record(server,identity,worldPosition,target,metric,IcsAlarmLatch.Direction.LOW,
                            lo==IcsAlarmLatch.Transition.ACTIVATED?IcsEventLedger.Kind.ACTIVATED:IcsEventLedger.Kind.CLEARED,value);
                notifyUpdate();
            }
        }
        // Server drives the in-world display; never advance client physics.
        if(now%20==Math.floorMod(worldPosition.asLong(),20))sendData();
    }

    public CompoundTag panel(){return panel(false);}
    public CompoundTag panel(boolean includeRbmk) {
        if(matrixInstrument())return matrixPanel();
        CompoundTag out = new CompoundTag();
        out.putString("kind", "ics_panel");
        showAccess(out);
        out.putUUID("token", identity);
        out.putString("device", getBlockState().getBlock() instanceof IcsPanelBlock b
                ? b.form().name().toLowerCase(java.util.Locale.ROOT) : "monitor");
        out.putBoolean("linked", target != null);
        out.putString("metric", metric);
        out.putString("radioChannel",virtualInstrument()?virtualChannel:radioChannel);
        out.putString("virtualChannel",virtualChannel);
        out.putBoolean("wiredMode",requireCable);
        out.putBoolean("redstoneEnabled",redstoneEnabled);
        out.putInt("redstonePower",redstoneOutput());
        out.putString("routeStatus",virtualInstrument()?"VIRTUAL":radioInstrument()?"RADIO":requireCable?routeState.name():"DIRECT");
        writeAlarmState(out,"high",high);
        writeAlarmState(out,"low",low);
        if (target != null) {
            out.putInt("x", target.getX());
            out.putInt("y", target.getY());
            out.putInt("z", target.getZ());
        }
        if (!(level instanceof ServerLevel server) || target == null) {
            out.putString("quality", IcsSignalBus.Quality.OFFLINE.name());
            return out;
        }
        if(requireCable && routeState!=IcsNetworkRoutes.Status.CONNECTED){
            out.putString("quality",IcsSignalBus.Quality.OFFLINE.name());
            return out;
        }
        var bus = IcsServerTelemetry.bus(server);
        var key = IcsServerTelemetry.key(server, target, metric);
        var sample = bus.current(key, server.getGameTime());
        var rpmSetpoint=bus.current(IcsServerTelemetry.key(server,target,"target_rpm"),server.getGameTime());
        if(rpmSetpoint.quality()==IcsSignalBus.Quality.GOOD&&rpmSetpoint.value().isPresent()){
            out.putBoolean("controlTargetRpmValid",true);
            out.putDouble("controlTargetRpm",rpmSetpoint.value().getAsDouble());
        }
        out.putString("quality", sample.quality().name());
        out.putLong("sampleTick", sample.tick());
        out.putString("unit", sample.unit());
        out.putBoolean("hasValue", sample.value().isPresent());
        if (sample.value().isPresent()) out.putDouble("value", sample.value().getAsDouble());
        var history = new ListTag();
        for (var entry : bus.history(key, 56)) {
            var item = new CompoundTag();
            item.putLong("tick", entry.tick());
            item.putBoolean("valid", entry.quality() == IcsSignalBus.Quality.GOOD && entry.value().isPresent());
            if (entry.value().isPresent()) item.putDouble("value", entry.value().getAsDouble());
            history.add(item);
        }
        out.put("history", history);
        var archive=new ListTag();
        for(var entry:IcsHistorianSavedData.open(server).recent(key,24)){
            var item=new CompoundTag();
            item.putLong("tick",entry.tick());
            item.putDouble("value",entry.value());
            item.putString("unit",entry.unit());
            archive.add(item);
        }
        out.put("archive",archive);
        if(getBlockState().getBlock() instanceof IcsPanelBlock block
                && block.form()==IcsPanelBlock.Form.MONITOR){
            boolean source=IcsHbmRbmkPanel.available(server,target);
            out.putBoolean("rbmkAvailable",source);
            if(source&&includeRbmk)out.put("rbmk",IcsHbmRbmkPanel.snapshot(server,target));
        }
        out.putBoolean("highAlarm", high.active()
                || bus.alarm(key,IcsSignalBus.Direction.HIGH).map(IcsSignalBus.AlarmState::active).orElse(false));
        out.putBoolean("lowAlarm", low.active()
                || bus.alarm(key,IcsSignalBus.Direction.LOW).map(IcsSignalBus.AlarmState::active).orElse(false));
        return out;
    }

    private static void writeAlarmState(CompoundTag data,String name,IcsAlarmLatch latch){
        data.putBoolean(name+"Enabled",latch.enabled());
        data.putBoolean(name+"Active",latch.active());
        data.putBoolean(name+"Acknowledged",latch.acknowledged());
        data.putDouble(name+"Threshold",latch.threshold());
        data.putDouble(name+"Hysteresis",latch.hysteresis());
    }
    private static CompoundTag serializeAlarm(IcsAlarmLatch alarm){
        var n=new CompoundTag();
        n.putBoolean("Enabled",alarm.enabled());
        n.putBoolean("Active",alarm.active());
        n.putBoolean("Acknowledged",alarm.acknowledged());
        n.putDouble("Threshold",alarm.threshold());
        n.putDouble("Hysteresis",alarm.hysteresis());
        n.putLong("LastTick",alarm.lastSampleTick());
        return n;
    }
    private static void deserializeAlarm(IcsAlarmLatch alarm,CompoundTag tag){
        try{
            if(!tag.contains("Threshold",99)||!tag.contains("Hysteresis",99))return;
            alarm.restore(tag.getBoolean("Enabled"),tag.getDouble("Threshold"),
                    tag.getDouble("Hysteresis"),tag.getBoolean("Active"),
                    tag.getBoolean("Acknowledged"),tag.contains("LastTick",4)?tag.getLong("LastTick"):-1);
        }catch(IllegalArgumentException ex){alarm.configure(false,0,0);}
    }
    private void resetAlarmStates(){
        high.restore(high.enabled(),high.threshold(),high.hysteresis(),false,false,-1);
        low.restore(low.enabled(),low.threshold(),low.hysteresis(),false,false,-1);
    }

    /** Only enumerated operations accepted, never arbitrary remote machine commands. */
    public void configure(ServerPlayer player, CompoundTag request) {
        if (!(level instanceof ServerLevel server) || request == null
                || !request.hasUUID("token") || !identity.equals(request.getUUID("token"))
                || player.isSpectator() || !player.getAbilities().mayBuild
                || !level.mayInteract(player, worldPosition) || !canEdit(player))
            throw new IllegalArgumentException("ICS access denied or stale instrument identity");
        String action = request.getString("action");
        if("redstoneOutput".equals(action)){
            if(matrixInstrument()||radioInstrument()||!request.contains("enabled",1))
                throw new IllegalArgumentException("ICS Redstone output unavailable");
            int previous=redstoneOutput();
            redstoneEnabled=request.getBoolean("enabled");
            notifyUpdate();
            notifyRedstoneChange(previous);
            return;
        }
        if("aclGrant".equals(action)||"aclRevoke".equals(action)||"aclClaim".equals(action)){
            if(!canManage(player))throw new IllegalArgumentException("ICS owner permission required");
            if("aclClaim".equals(action)){
                if(access.owner()!=null)throw new IllegalArgumentException("ICS instrument already claimed");
                access.claim(player.getUUID());
            }else{
                if(!request.hasUUID("user"))throw new IllegalArgumentException("ICS user UUID required");
                UUID user=request.getUUID("user");
                if("aclRevoke".equals(action))access.revoke(user);
                else access.grant(user,IcsAccessList.Role.valueOf(request.getString("role")));
            }
            notifyUpdate();
            return;
        }
        if("rbmkAz5".equals(action)||"rbmkScreen".equals(action)||"rbmkRod".equals(action)){
            if(!canOperate(player)||!request.getBoolean("confirmed")
                    ||!(getBlockState().getBlock() instanceof IcsPanelBlock block)
                    ||block.form()!=IcsPanelBlock.Form.MONITOR
                    ||target==null||!request.contains("expectedTarget",4)
                    ||request.getLong("expectedTarget")!=target.asLong()
                    ||(requireCable && IcsCableNetwork.route(server,worldPosition,target)
                            !=IcsNetworkRoutes.Status.CONNECTED))
                throw new IllegalArgumentException("IED-ICS RBMK control denied");
            int index=request.contains("index",3)?request.getInt("index"):-1;
            double value=request.contains("target",99)?request.getDouble("target"):Double.NaN;
            IcsHbmRbmkPanel.operate(player,target,action,index,value,canOperate(player));
            notifyUpdate();
            return;
        }
        if("matrixSlot".equals(action)||"matrixClear".equals(action)){
            if(!matrixInstrument()||!request.contains("slot",3))
                throw new IllegalArgumentException("ICS matrix channel not configured");
            int slot=request.getInt("slot");
            if(slot<0||slot>=IcsMatrixState.CHANNELS)
                throw new IllegalArgumentException("ICS matrix channel out of bounds");
            if("matrixClear".equals(action))matrix.clear(slot);
            else{
                for(String coord:new String[]{"x","y","z"})
                    if(!request.contains(coord,3))
                        throw new IllegalArgumentException("ICS matrix target missing coordinate");
                String signal=request.getString("metric");
                BlockPos next=new BlockPos(request.getInt("x"),request.getInt("y"),request.getInt("z"));
                if(!server.getWorldBorder().isWithinBounds(next)||
                        next.getY()<level.getMinBuildHeight()||
                        next.getY()>=level.getMaxBuildHeight())
                    throw new IllegalArgumentException("ICS matrix target outside world");
                matrix.set(slot,next.asLong(),signal);
            }
            resetMatrixRoute(slot);
            notifyUpdate();
            return;
        }
        if("radioChannel".equals(action)){
            if(!radioInstrument())throw new IllegalArgumentException("This is not an RTTY receiver");
            String proposed=request.getString("channel");
            if(!proposed.isEmpty()&&!proposed.matches("[A-Za-z0-9_./:-]{1,48}"))
                throw new IllegalArgumentException("Invalid radio channel");
            boolean wasVirtual=virtualInstrument();
            if(wasVirtual){virtualChannel="";virtualOwner=null;target=worldPosition;metric="rtty_value";}
            if(wasVirtual||!proposed.equals(radioChannel)){
                radioChannel=proposed;
                IcsServerTelemetry.bus(server).publish(IcsServerTelemetry.key(server,worldPosition,"rtty_value"),
                        server.getGameTime(),Double.NaN,"");
                resetAlarmStates();
                notifyUpdate();
            }
            return;
        }
        if("networkMode".equals(action)){
            if(radioInstrument()||virtualInstrument())throw new IllegalArgumentException("Wireless receiver has no cable route");
            if(matrixInstrument()){
                requireCable=request.getBoolean("wired");
                for(int i=0;i<IcsMatrixState.CHANNELS;i++)resetMatrixRoute(i);
                notifyUpdate();
                return;
            }
            if(!request.contains("wired",1))
                throw new IllegalArgumentException("ICS network mode missing");
            requireCable=request.getBoolean("wired");
            routeState=IcsNetworkRoutes.Status.DISCONNECTED;
            routeCheckedAt=Long.MIN_VALUE;
            notifyUpdate();
            return;
        }
        if ("alarmHigh".equals(action) || "alarmLow".equals(action)){
            if(!request.contains("enabled",1)||!request.contains("threshold",99)
                    ||!request.contains("hysteresis",99))
                throw new IllegalArgumentException("ICS incomplete alarm settings");
            var latch="alarmHigh".equals(action)?high:low;
            int previous=redstoneOutput();
            latch.configure(request.getBoolean("enabled"),request.getDouble("threshold"),
                    request.getDouble("hysteresis"));
            notifyRedstoneChange(previous);
            if(target!=null)IcsAlarmJournal.open(server).record(server,identity,worldPosition,target,metric,
                    "alarmHigh".equals(action)?IcsAlarmLatch.Direction.HIGH:IcsAlarmLatch.Direction.LOW,
                    IcsEventLedger.Kind.CONFIGURED,java.util.OptionalDouble.empty());
            notifyUpdate();
            return;
        }
        if ("ackHigh".equals(action) || "ackLow".equals(action)){
            if(("ackHigh".equals(action)?high:low).acknowledge()){
                if(target!=null)IcsAlarmJournal.open(server).record(server,identity,worldPosition,target,metric,
                        "ackHigh".equals(action)?IcsAlarmLatch.Direction.HIGH:IcsAlarmLatch.Direction.LOW,
                        IcsEventLedger.Kind.ACKNOWLEDGED,java.util.OptionalDouble.empty());
                notifyUpdate();
            }
            return;
        }
        if ("trip".equals(action)||"speed".equals(action)||"stop".equals(action)
                ||"brake".equals(action)||"relief".equals(action)){
            if (!canOperate(player) || !request.getBoolean("confirmed")
                    || !(getBlockState().getBlock() instanceof IcsPanelBlock panel)
                    || target==null || !server.hasChunkAt(target)
                    || !server.getWorldBorder().isWithinBounds(target)
                    || !request.contains("expectedTarget",4)
                    || request.getLong("expectedTarget")!=target.asLong()
                    || requireCable && IcsCableNetwork.route(server,worldPosition,target)!=IcsNetworkRoutes.Status.CONNECTED)
                throw new IllegalArgumentException("ICS remote control denied, stale or disconnected");
            if(!("trip".equals(action) && panel.form()==IcsPanelBlock.Form.BUTTON)
                    && panel.form()!=IcsPanelBlock.Form.MONITOR)
                throw new IllegalArgumentException("ICS actuator does not support this operation");
            if(!(server.getBlockEntity(target) instanceof
                    io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.LeviathanPartEntity machine)
                    ||!machine.hasPanel())
                throw new IllegalArgumentException("ICS target is not an available loaded Leviathan");
            // Original Leviathan panel issues the server-owned operation token.
            // No raw graph mutation, unvalidated ROR broadcast or new physics.
            CompoundTag live=machine.panel();
            if(!live.hasUUID("token"))throw new IllegalStateException("ICS target identity unavailable");
            CompoundTag safe=new CompoundTag();
            safe.putUUID("token",live.getUUID("token"));
            if("trip".equals(action))safe.putString("action","trip");
            else if("brake".equals(action))safe.putString("action","shaftBrake");
            else if("relief".equals(action))safe.putString("action","ventExhaust");
            else{
                if("speed".equals(action)){
                    if(!request.contains("rpm",99))throw new IllegalArgumentException("Missing RPM setpoint");
                    double rpm=request.getDouble("rpm");
                    if(!Double.isFinite(rpm)||rpm<0||rpm>1600)
                        throw new IllegalArgumentException("Governor target must be 0-1600 RPM");
                    safe.putDouble("targetRpm",rpm);
                }else safe.putDouble("targetRpm",live.getDouble("targetRpm"));
                safe.putString("action","apply");
                safe.putString("mode","speed".equals(action)?"SPEED":"STOP");
                safe.putDouble("manualOpening",live.getDouble("manualOpening"));
                safe.putDouble("kp",live.getDouble("kp"));
                safe.putDouble("ki",live.getDouble("ki"));
                safe.putDouble("ramp",live.getDouble("ramp"));
                safe.putString("targetGrade",live.getString("targetGrade"));
                safe.putBoolean("resetTrip",false);
            }
            machine.configurePanel(player,safe);
            player.sendSystemMessage(net.minecraft.network.chat.Component.translatable("ied.ics.remote_applied"));
            return;
        }
        if ("unlink".equals(action)) {
            if(radioInstrument())throw new IllegalArgumentException("Configure the radio channel instead");
            virtualChannel="";virtualOwner=null;
            target = null;
            metric = "rpm";
            resetAlarmStates();
            routeState=IcsNetworkRoutes.Status.DISCONNECTED;
            routeCheckedAt=Long.MIN_VALUE;
            notifyUpdate();
            return;
        }
        if (!"link".equals(action)) throw new IllegalArgumentException("ICS unsupported action");
        if(radioInstrument())throw new IllegalArgumentException("Configure the radio channel instead");
        for (String coordinate : new String[]{"x", "y", "z"})
            if (!request.contains(coordinate, 3)) throw new IllegalArgumentException("ICS missing coordinate");
        String nextMetric = request.getString("metric");
        if (!nextMetric.matches("[a-z][a-z0-9_]{0,47}"))
            throw new IllegalArgumentException("ICS invalid signal");
        BlockPos next = new BlockPos(request.getInt("x"), request.getInt("y"), request.getInt("z"));
        if (next.getY() < level.getMinBuildHeight() || next.getY() >= level.getMaxBuildHeight()
                || !server.getWorldBorder().isWithinBounds(next))
            throw new IllegalArgumentException("ICS position outside world limits");
        // A remote machine may be unloaded. Do not force load it just to save a link.
        if(!next.equals(target)||!nextMetric.equals(metric))resetAlarmStates();
        virtualChannel="";virtualOwner=null;
        target = next;
        metric = nextMetric;
        routeState=IcsNetworkRoutes.Status.DISCONNECTED;
        routeCheckedAt=Long.MIN_VALUE;
        notifyUpdate();
    }

    @Override protected void write(CompoundTag tag, boolean client) {
        super.write(tag, client);
        if (client){
            if(matrixInstrument()){
                var list=new ListTag();
                if(level instanceof ServerLevel server){
                    for(var row:matrixPanel().getList("matrix",10)){
                        var entry=(CompoundTag)row;
                        var copy=new CompoundTag();
                        copy.putString("Metric",entry.getString("metric"));
                        copy.putString("Quality",entry.getString("quality"));
                        copy.putString("Unit",entry.getString("unit"));
                        copy.putBoolean("Valid",entry.getBoolean("hasValue"));
                        if(entry.getBoolean("hasValue"))copy.putDouble("Value",entry.getDouble("value"));
                        list.add(copy);
                    }
                }
                tag.put("IcsMatrixDisplay",list);
                return;
            }
            var shown = new CompoundTag();
            shown.putBoolean("Linked",target!=null);
            shown.putString("Metric",metric);
            shown.putString("Quality","OFFLINE");
            shown.putLong("SampleTick",-1);
            if(target!=null && level instanceof ServerLevel server
                    && (!requireCable || routeState==IcsNetworkRoutes.Status.CONNECTED)){
                var sample=IcsServerTelemetry.bus(server).current(IcsServerTelemetry.key(server,target,metric),server.getGameTime());
                shown.putString("Quality",sample.quality().name());
                shown.putString("Unit",sample.unit());
                shown.putLong("SampleTick",sample.tick());
                shown.putBoolean("Valid",sample.value().isPresent());
                if(sample.value().isPresent())shown.putDouble("Value",sample.value().getAsDouble());
                if(getBlockState().getBlock() instanceof IcsPanelBlock block
                       && block.form()==IcsPanelBlock.Form.GRAPH){
                    var trace=new net.minecraft.nbt.ListTag();
                    for(var entry:IcsServerTelemetry.bus(server).history(IcsServerTelemetry.key(server,target,metric),24)){
                        var sampleTag=new CompoundTag();
                        boolean good=entry.quality()==IcsSignalBus.Quality.GOOD&&entry.value().isPresent();
                        sampleTag.putBoolean("Valid",good);
                        if(good)sampleTag.putDouble("Value",entry.value().getAsDouble());
                        trace.add(sampleTag);
                    }
                    shown.put("Trace",trace);
                }
            }
            shown.putBoolean("HighAlarm",high.active());
            shown.putBoolean("LowAlarm",low.active());
            tag.put("IcsDisplay",shown);
            return;
        }
        tag.putUUID("IcsIdentity", identity);
        if(access.owner()!=null)tag.putUUID("IcsAccessOwner",access.owner());
        var grants=new ListTag();
        for(var e:access.delegates().entrySet()){
            var t=new CompoundTag();
            t.putUUID("User",e.getKey());
            t.putString("Role",e.getValue().name());
            grants.add(t);
        }
        tag.put("IcsAccessGrants",grants);
        if (target != null) tag.putLong("IcsTarget", target.asLong());
        tag.putString("IcsMetric", metric);
        if(matrixInstrument()){
            var list=new ListTag();
            for(int i=0;i<IcsMatrixState.CHANNELS;i++){
                var slot=matrix.get(i);
                if(slot==null)continue;
                var row=new CompoundTag();
                row.putInt("Slot",i);
                row.putLong("Target",slot.position());
                row.putString("Metric",slot.metric());
                list.add(row);
            }
            tag.put("IcsMatrixSlots",list);
        }
        tag.putString("IcsRadioChannel",radioChannel);
        if(virtualInstrument()){tag.putString("IcsVirtualChannel",virtualChannel);tag.putUUID("IcsVirtualOwner",virtualOwner);}
        tag.putBoolean("IcsRequireCable",requireCable);
        tag.putBoolean("IcsRedstoneEnabled",redstoneEnabled);
        tag.put("IcsAlarmHigh",serializeAlarm(high));
        tag.put("IcsAlarmLow",serializeAlarm(low));
    }

    @Override protected void read(CompoundTag tag, boolean client) {
        super.read(tag, client);
        if (client){
            if(matrixInstrument()){
                var incoming=new java.util.ArrayList<MatrixReading>();
                var list=tag.getList("IcsMatrixDisplay",10);
                for(int i=0;i<Math.min(IcsMatrixState.CHANNELS,list.size());i++){
                    var row=list.getCompound(i);
                    String metric=row.getString("Metric"),quality=row.getString("Quality"),unit=row.getString("Unit");
                    double value=row.getDouble("Value");
                    incoming.add(new MatrixReading(metric.length()<=48?metric:"",
                            quality.length()<=16?quality:"INVALID",unit.length()<=24?unit:"",
                            value,row.getBoolean("Valid")&&Double.isFinite(value)));
                }
                matrixVisual=java.util.List.copyOf(incoming);
                return;
            }
            var shown=tag.getCompound("IcsDisplay");
            String m=shown.getString("Metric"),q=shown.getString("Quality"),unit=shown.getString("Unit");
            var trace=new java.util.ArrayList<TracePoint>();
            var series=shown.getList("Trace",10);
            for(int i=0;i<Math.min(24,series.size());i++){
                var point=series.getCompound(i);
                boolean valid=point.getBoolean("Valid")&&Double.isFinite(point.getDouble("Value"));
                trace.add(new TracePoint(valid,valid?point.getDouble("Value"):0));
            }
            visual=new DisplayState(shown.getBoolean("Linked"),m.length()<=48?m:"",
                q.length()<=16?q:"INVALID",unit.length()<=24?unit:"",
                shown.getDouble("Value"),shown.getBoolean("Valid"),shown.getBoolean("HighAlarm"),
                shown.getBoolean("LowAlarm"),shown.getLong("SampleTick"),trace);
            return;
        }
        if (tag.hasUUID("IcsIdentity")) identity = tag.getUUID("IcsIdentity");
        UUID owner=tag.hasUUID("IcsAccessOwner")?tag.getUUID("IcsAccessOwner"):null;
        var entries=new java.util.LinkedHashMap<UUID,IcsAccessList.Role>();
        for(var item:tag.getList("IcsAccessGrants",10)){
            if(!(item instanceof CompoundTag grant)||!grant.hasUUID("User"))continue;
            try{entries.put(grant.getUUID("User"),
                    IcsAccessList.Role.valueOf(grant.getString("Role")));}
            catch(IllegalArgumentException ignored){}
        }
        try{access.restore(owner,entries);}
        catch(IllegalArgumentException ignored){access.restore(owner,java.util.Map.of());}
        target = tag.contains("IcsTarget", 4) ? BlockPos.of(tag.getLong("IcsTarget")) : null;
        String saved = tag.getString("IcsMetric");
        metric = saved.matches("[a-z][a-z0-9_]{0,47}") ? saved : "rpm";
        String channel=tag.getString("IcsRadioChannel");
        radioChannel=channel.matches("[A-Za-z0-9_./:-]{1,48}")?channel:"";
        // 172.49 worlds had no network cable; preserve those existing links as direct.
        requireCable=tag.contains("IcsRequireCable",1)&&tag.getBoolean("IcsRequireCable");
        redstoneEnabled=tag.contains("IcsRedstoneEnabled",1)&&tag.getBoolean("IcsRedstoneEnabled");
        routeState=IcsNetworkRoutes.Status.DISCONNECTED;
        routeCheckedAt=Long.MIN_VALUE;
        String savedVirtual=tag.getString("IcsVirtualChannel");
        virtualOwner=tag.hasUUID("IcsVirtualOwner")?tag.getUUID("IcsVirtualOwner"):null;
        virtualChannel=UniversalLinkChannels.validName(savedVirtual)&&virtualOwner!=null?savedVirtual:"";
        if(virtualInstrument()){
            target=worldPosition;metric="virtual_value";requireCable=false;
        }else if(radioInstrument()){
            target=worldPosition;
            metric="rtty_value";
            requireCable=false;
        }
        if(matrixInstrument() && tag.contains("IcsMatrixSlots",9)){
            for(var raw:tag.getList("IcsMatrixSlots",10)){
                if(!(raw instanceof CompoundTag row))continue;
                int slot=row.getInt("Slot");
                if(slot<0||slot>=IcsMatrixState.CHANNELS
                        ||!row.contains("Target",4))continue;
                try{matrix.set(slot,row.getLong("Target"),row.getString("Metric"));}
                catch(IllegalArgumentException ignored){}
            }
        }
        if(tag.contains("IcsAlarmHigh",10))deserializeAlarm(high,tag.getCompound("IcsAlarmHigh"));
        if(tag.contains("IcsAlarmLow",10))deserializeAlarm(low,tag.getCompound("IcsAlarmLow"));
    }
}
