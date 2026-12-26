package io.github.jvfl2006.industrialelectrodynamics.ics;

import io.github.jvfl2006.industrialelectrodynamics.IndustrialElectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.IcsNativeReadAdapter;
import io.github.jvfl2006.industrialelectrodynamics.IcsForgeCapabilityAdapter;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Dimension-local, named telemetry and remote-control channels. No solver writes or chunk tickets. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class UniversalLinkChannels extends SavedData {
    public static final int MAX_CHANNELS=256, MAX_PER_OWNER=128, SAMPLES_PER_TICK=8;
    public static final int MAX_CONTROLS=256, MAX_CONTROLS_PER_OWNER=128;

    public record Source(long pos,String block,String metric){}
    public record Entry(UUID owner,Source source){}
    public record ControlTarget(long pos,String block,String command,String params){}
    public record ControlEntry(UUID owner,ControlTarget target){}

    private record Sample(long captured,IcsSignalBus.Reading reading){}

    private final Map<String,Entry> channels=new LinkedHashMap<>();
    private final Map<String,Sample> samples=new HashMap<>();
    private final Map<String,String> radioNames=new HashMap<>();

    private final Map<String,ControlEntry> controls=new LinkedHashMap<>();
    private final Map<String,String> controlAliases=new HashMap<>();

    private int cursor;

    public static boolean validName(String name){return name!=null&&name.matches("[A-Za-z0-9_.-]{1,32}");}
    public static boolean validMetric(String metric){return metric!=null&&metric.matches("[a-z][a-z0-9_]{0,47}");}
    public static boolean validCommand(String command){return command!=null&&command.matches("[a-z][a-z0-9_<>#]{0,47}");}
    public static boolean validParams(String params){return params!=null&&params.length()<=64&&params.chars().noneMatch(c->Character.isISOControl(c));}
    private static boolean validBlock(String id){return id!=null&&id.length()<=128&&id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+");}

    public static UniversalLinkChannels get(ServerLevel level){
        return level.getDataStorage().computeIfAbsent(UniversalLinkChannels::load,UniversalLinkChannels::new,"ied_universal_link_v1");
    }

    public static UniversalLinkChannels load(CompoundTag tag){
        var state=new UniversalLinkChannels();
        var rows=tag.getList("channels",Tag.TAG_COMPOUND);
        for(int i=0;i<Math.min(rows.size(),MAX_CHANNELS);i++){
            var raw=rows.get(i);
            if(!(raw instanceof CompoundTag row)||!row.hasUUID("owner")||!row.contains("pos",Tag.TAG_LONG))continue;
            String name=row.getString("name");
            var source=new Source(row.getLong("pos"),row.getString("block"),row.getString("metric"));
            state.put(row.getUUID("owner"),name,source);
        }
        var ctrlRows=tag.getList("controls",Tag.TAG_COMPOUND);
        for(int i=0;i<Math.min(ctrlRows.size(),MAX_CONTROLS);i++){
            var raw=ctrlRows.get(i);
            if(!(raw instanceof CompoundTag row)||!row.hasUUID("owner")||!row.contains("pos",Tag.TAG_LONG))continue;
            String name=row.getString("name");
            var target=new ControlTarget(row.getLong("pos"),row.getString("block"),row.getString("command"),row.getString("params"));
            state.putControl(row.getUUID("owner"),name,target);
        }
        return state;
    }

    @Override public CompoundTag save(CompoundTag tag){
        var list=new ListTag();
        channels.forEach((name,entry)->{
            var row=new CompoundTag();
            row.putString("name",name);row.putUUID("owner",entry.owner());
            row.putLong("pos",entry.source().pos());row.putString("block",entry.source().block());
            row.putString("metric",entry.source().metric());list.add(row);
        });
        tag.put("channels",list);

        if(!controls.isEmpty()){
            var ctrlList=new ListTag();
            controls.forEach((name,entry)->{
                var row=new CompoundTag();
                row.putString("name",name);row.putUUID("owner",entry.owner());
                row.putLong("pos",entry.target().pos());row.putString("block",entry.target().block());
                row.putString("command",entry.target().command());row.putString("params",entry.target().params());
                ctrlList.add(row);
            });
            tag.put("controls",ctrlList);
        }
        return tag;
    }

    public List<String> owned(UUID owner){
        return channels.entrySet().stream().filter(e->e.getValue().owner().equals(owner)).map(Map.Entry::getKey).sorted().toList();
    }
    public Entry ownedEntry(UUID owner,String name){
        Entry e=channels.get(name);return e!=null&&e.owner().equals(owner)?e:null;
    }
    public boolean put(UUID owner,String name,Source source){
        if(owner==null||!validName(name)||source==null||!validBlock(source.block())||!validMetric(source.metric()))return false;
        Entry previous=channels.get(name);
        if(previous!=null&&!previous.owner().equals(owner))return false;
        if(previous==null&&(channels.size()>=MAX_CHANNELS||owned(owner).size()>=MAX_PER_OWNER))return false;
        String alias=HbmVirtualChannelId.of(owner,name);
        String collision=radioNames.get(alias);if(collision!=null&&!collision.equals(name))return false;
        channels.put(name,new Entry(owner,source));radioNames.put(alias,name);samples.remove(name);setDirty();return true;
    }
    public boolean remove(UUID owner,String name){
        if(ownedEntry(owner,name)==null)return false;
        channels.remove(name);radioNames.remove(HbmVirtualChannelId.of(owner,name));samples.remove(name);setDirty();return true;
    }

    public List<String> ownedControls(UUID owner){
        return controls.entrySet().stream().filter(e->e.getValue().owner().equals(owner)).map(Map.Entry::getKey).sorted().toList();
    }
    public ControlEntry ownedControl(UUID owner,String name){
        ControlEntry e=controls.get(name);return e!=null&&e.owner().equals(owner)?e:null;
    }
    public boolean putControl(UUID owner,String name,ControlTarget target){
        if(owner==null||!validName(name)||target==null||!validBlock(target.block())||!validCommand(target.command())||!validParams(target.params()))return false;
        ControlEntry previous=controls.get(name);
        if(previous!=null&&!previous.owner().equals(owner))return false;
        if(previous==null&&(controls.size()>=MAX_CONTROLS||ownedControls(owner).size()>=MAX_CONTROLS_PER_OWNER))return false;
        String alias=HbmVirtualChannelId.controlOf(owner,name);
        String collision=controlAliases.get(alias);if(collision!=null&&!collision.equals(name))return false;
        controls.put(name,new ControlEntry(owner,target));controlAliases.put(alias,name);setDirty();return true;
    }
    public boolean removeControl(UUID owner,String name){
        if(ownedControl(owner,name)==null)return false;
        controls.remove(name);controlAliases.remove(HbmVirtualChannelId.controlOf(owner,name));setDirty();return true;
    }

    public IcsRorControl.ExecutionResult dispatchControl(ServerLevel level,UUID owner,String name,Object payload){
        ControlEntry entry=ownedControl(owner,name);
        if(entry==null)return new IcsRorControl.ExecutionResult(false,"Unknown or unauthorized control channel");
        return executeControlEntry(level,entry,payload);
    }

    public IcsRorControl.ExecutionResult dispatchControlAlias(ServerLevel level,String alias,Object payload){
        String name=controlAliases.get(alias);
        if(name==null)return new IcsRorControl.ExecutionResult(false,"Unknown control alias");
        ControlEntry entry=controls.get(name);
        if(entry==null)return new IcsRorControl.ExecutionResult(false,"Control entry missing");
        return executeControlEntry(level,entry,payload);
    }

    private IcsRorControl.ExecutionResult executeControlEntry(ServerLevel level,ControlEntry entry,Object payload){
        var target=entry.target();
        BlockPos pos=BlockPos.of(target.pos());
        if(!target.block().equals(blockId(level,pos))){
            return new IcsRorControl.ExecutionResult(false,"Target block missing, unloaded, or replaced");
        }
        String resolvedParams=resolvePayloadParams(target.params(),payload);
        if(resolvedParams==null){
            // Edge-triggered off signal for a trigger-only command; safely ignore without error.
            return new IcsRorControl.ExecutionResult(true,"Ignored off edge");
        }
        return IcsRorControl.execute(level,pos,target.command(),resolvedParams);
    }

    /**
     * Resolves configured parameter template ("on|off" or "single") against an incoming
     * button/lever payload. Returns null if an OFF signal should be ignored for a parameterless trigger.
     */
    public static String resolvePayloadParams(String configured,Object payload){
        String cfg=configured==null?"":configured.trim();
        String raw=payload==null?"":String.valueOf(payload).trim();
        int pipe=cfg.indexOf('|');
        boolean hasSplit=pipe>=0;
        String onVal=hasSplit?cfg.substring(0,pipe).trim():cfg;
        String offVal=hasSplit?cfg.substring(pipe+1).trim():"";

        if(raw.isEmpty()||raw.equalsIgnoreCase("1")||raw.equalsIgnoreCase("true")||raw.equalsIgnoreCase("on")){
            return onVal;
        }
        if(raw.equalsIgnoreCase("0")||raw.equalsIgnoreCase("false")||raw.equalsIgnoreCase("off")){
            if(hasSplit)return offVal;
            return cfg.isEmpty()?null:raw;
        }
        return raw;
    }

    public IcsSignalBus.Reading reading(UUID owner,String name,long now){
        if(ownedEntry(owner,name)==null)return null;
        Sample sample=samples.get(name);
        if(sample==null||now<sample.captured()||now-sample.captured()>40||now<sample.reading().tick()||now-sample.reading().tick()>40)return null;
        return sample.reading();
    }

    /** Read-only native HBM delivery; no source scanning on a panel poll. */
    public IcsSignalBus.Reading radioReading(ServerLevel level,String alias){
        String name=radioNames.get(alias);if(name==null)return null;
        Entry entry=channels.get(name);if(entry==null)return null;
        if(!entry.source().block().equals(blockId(level,BlockPos.of(entry.source().pos()))))return null;
        if((entry.source().block().equals("hbm_m:rbmk_key_pad")&&entry.source().metric().matches("button_[1-4]"))
            ||(entry.source().block().equals("hbm_m:rbmk_lever")&&entry.source().metric().matches("lever_[1-2]")))
            return HbmNativePanelLink.inputReading(level,BlockPos.of(entry.source().pos()),entry.source().metric());
        return reading(entry.owner(),name,level.getGameTime());
    }

    public static String blockId(ServerLevel level,BlockPos pos){
        if(!level.getWorldBorder().isWithinBounds(pos)||pos.getY()<level.getMinBuildHeight()||pos.getY()>=level.getMaxBuildHeight())return "";
        var chunk=level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
        if(chunk==null)return "";
        var entity=chunk.getBlockEntity(pos);
        if(!(chunk.getBlockState(pos).getBlock() instanceof RorInputBlock)&&(entity==null||entity.isRemoved()||entity instanceof IcsPanelEntity))return "";
        var id=ForgeRegistries.BLOCKS.getKey(chunk.getBlockState(pos).getBlock());
        return id==null?"":id.toString();
    }

    public static void observe(ServerLevel level,BlockPos pos){
        // Local input sources have registered block state, not an invented entity or remote command.
        var chunk=level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
        if(chunk!=null&&chunk.getBlockState(pos).getBlock() instanceof RorInputBlock input){input.observe(level,pos,chunk.getBlockState(pos));return;}
        // Failure of any optional adapter is local; the remaining adapters still run.
        try{IcsNativeReadAdapter.observe(level,pos);}catch(RuntimeException|LinkageError ignored){}
        try{IcsLeviathanTelemetry.observe(level,pos);}catch(RuntimeException|LinkageError ignored){}
        try{IcsForgeCapabilityAdapter.observe(level,pos);}catch(RuntimeException|LinkageError ignored){}
        try{IcsExternalTelemetryRegistry.observe(level,pos);}catch(RuntimeException|LinkageError ignored){}
        try{HbmNativePanelLink.observeInputs(level,pos);}catch(RuntimeException|LinkageError ignored){}
        try{IcsHbmRorTelemetry.observe(level,pos);}catch(RuntimeException|LinkageError ignored){}
        try{IcsHbmRbmkTelemetry.observe(level,pos);}catch(RuntimeException|LinkageError ignored){}
    }

    public static List<String> metrics(ServerLevel level,BlockPos pos){
        if(blockId(level,pos).isEmpty())return List.of();
        var bus=IcsServerTelemetry.bus(level);
        long now=level.getGameTime();
        return bus.signalsAt(level.dimension().location().toString(),pos.asLong()).stream()
            .filter(k->bus.current(k,now).quality()==IcsSignalBus.Quality.GOOD)
            .map(IcsSignalBus.Key::metric).distinct().sorted().limit(256).toList();
    }

    private void tick(ServerLevel level){
        if(channels.isEmpty())return;
        var keys=List.copyOf(channels.keySet());
        var observed=new HashSet<Long>();
        for(int i=0;i<Math.min(SAMPLES_PER_TICK,keys.size());i++){
            String name=keys.get(Math.floorMod(cursor++,keys.size()));
            Entry entry=channels.get(name);
            if(entry==null)continue;
            var src=entry.source();var pos=BlockPos.of(src.pos());
            try{
                if(!src.block().equals(blockId(level,pos))){samples.remove(name);continue;}
                if(observed.add(pos.asLong()))observe(level,pos);
                long now=level.getGameTime();
                var reading=IcsServerTelemetry.bus(level).current(IcsServerTelemetry.key(level,pos,src.metric()),now);
                if(!reading.observedAt(now))samples.remove(name);
                else samples.put(name,new Sample(now,reading));
            }catch(RuntimeException|LinkageError ignored){samples.remove(name);}
        }
    }

    @SubscribeEvent public static void onTick(TickEvent.LevelTickEvent event){
        if(event.phase==TickEvent.Phase.END&&event.level instanceof ServerLevel level)
            get(level).tick(level);
    }
}
