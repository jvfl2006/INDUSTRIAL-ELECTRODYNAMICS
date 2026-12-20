package io.github.jvfl2006.industrialelectrodynamics;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.minecraft.nbt.*;

/** Narrow, one-time migration for the two experimental 173 DC-DC device IDs.
 * Never creates a new blank authority or edits a valid unrelated record. */
final class DcDcSaveRescue {
    private DcDcSaveRescue(){}
    private static boolean obsolete(String kind){
        return "dc_dc:COMPACT".equals(kind)||"dc_dc:INDUSTRIAL".equals(kind);
    }
    private static Set<UUID> cleanGraph(CompoundTag graph,Set<UUID> removedDevices){
        var retired=new LinkedHashSet<UUID>();
        if(!(graph.get("Devices") instanceof ListTag devices))return retired;
        var removed=new HashSet<UUID>();
        var seen=new HashSet<UUID>();
        for(var entry:devices){
            if(!(entry instanceof CompoundTag t)||!t.hasUUID("Id"))continue;
            UUID id=t.getUUID("Id");
            if(!seen.add(id))throw new IllegalArgumentException("ambiguous duplicate device in DC-DC rescue");
            if(obsolete(t.getString("Type")))removed.add(id);
        }
        if(removed.isEmpty())return retired;
        if(!(graph.get("Cables") instanceof ListTag cables))throw new IllegalArgumentException("missing cable list during DC-DC rescue");
        for(int i=devices.size()-1;i>=0;i--){
            var t=devices.getCompound(i);
            if(t.hasUUID("Id")&&removed.contains(t.getUUID("Id")))devices.remove(i);
        }
        var seenCables=new HashSet<UUID>();
        for(var entry:cables){
            if(!(entry instanceof CompoundTag t)||!t.hasUUID("Id"))
                throw new IllegalArgumentException("invalid cable during DC-DC rescue");
            if(!seenCables.add(t.getUUID("Id")))throw new IllegalArgumentException("ambiguous duplicate cable during DC-DC rescue");
        }
        for(int i=cables.size()-1;i>=0;i--){
            var t=cables.getCompound(i);
            if((t.hasUUID("A")&&removed.contains(t.getUUID("A")))||(t.hasUUID("B")&&removed.contains(t.getUUID("B")))){
                retired.add(t.getUUID("Id"));cables.remove(i);
            }
        }
        if(graph.get("NumericallySuspended") instanceof ListTag list){
            for(int i=list.size()-1;i>=0;i--)if(removed.contains(NbtUtils.loadUUID(list.get(i))))list.remove(i);
        }
        if(graph.get("NumericalDiagnostics") instanceof ListTag list){
            for(int i=list.size()-1;i>=0;i--){
                var t=list.getCompound(i);
                if((t.hasUUID("Device")&&removed.contains(t.getUUID("Device")))||
                   (t.hasUUID("Representative")&&removed.contains(t.getUUID("Representative"))))list.remove(i);
            }
        }
        removedDevices.addAll(removed);
        return retired;
    }
    private static boolean hasConverter(CompoundTag graph){
        for(var entry:graph.getList("Devices",10))if(entry instanceof CompoundTag t&&obsolete(t.getString("Type")))return true;
        return false;
    }
    /** null means not applicable. Original tag is never mutated. */
    static CompoundTag candidate(CompoundTag original){
        if(original.getInt("Schema")!=1||!"NATIVE".equals(original.getString("Owner"))||
           !original.contains("Grid",10)||!original.contains("Initial",10))return null;
        if(!hasConverter(original.getCompound("Grid"))&&!hasConverter(original.getCompound("Initial")))return null;
        var next=original.copy();
        var removed=new HashSet<UUID>();
        var retired=cleanGraph(next.getCompound("Grid"),removed);
        // Fence obsolete identities from the current graph, not historical IDs
        // which could legitimately have been replaced in the accepted graph.
        if(!removed.isEmpty()){
            if(next.contains("RecoveryBlockedDevices")&&!(next.get("RecoveryBlockedDevices") instanceof ListTag))throw new IllegalArgumentException("invalid recovery fence");
            var blocked=next.getList("RecoveryBlockedDevices",11);
            if(next.contains("RecoveryBlockedDevices")&&blocked.size()!=((ListTag)next.get("RecoveryBlockedDevices")).size())throw new IllegalArgumentException("invalid recovery fence IDs");
            var existing=new HashSet<UUID>();for(var entry:blocked)existing.add(NbtUtils.loadUUID(entry));
            removed.stream().filter(id->!existing.contains(id)).sorted().forEach(id->blocked.add(NbtUtils.createUUID(id)));
            next.put("RecoveryBlockedDevices",blocked);
        }
        cleanGraph(next.getCompound("Initial"),removed);
        if(removed.isEmpty())return null;
        if(!retired.isEmpty()){
            if(next.contains("RetiredCables")&&!next.contains("RetiredCables",9))
                throw new IllegalArgumentException("invalid retired cable list during DC-DC rescue");
            var ids=next.getList("RetiredCables",11);
            if(next.contains("RetiredCables")&&ids.size()!=((ListTag)next.get("RetiredCables")).size())
                throw new IllegalArgumentException("invalid retired cable IDs during DC-DC rescue");
            for(var entry:ids)retired.remove(NbtUtils.loadUUID(entry));
            retired.stream().sorted().forEach(id->ids.add(NbtUtils.createUUID(id)));
            next.put("RetiredCables",ids);
        }
        return next;
    }
    static NativeAuthoritySavedData load(CompoundTag original,Path path){
        NativeAuthoritySavedData validated=null;
        try{
            var next=candidate(original);
            if(next==null)return NativeAuthoritySavedData.loadFromWorld(original,path);
            // Compose the two record recovery passes in memory; write the raw
            // original backup once, only after the final graph validates.
            validated=NativeAuthoritySavedData.loadStrict(next);
            if(!validated.healthy()){
                validated.close();validated=null;
                var combined=NativeSaveRecordRecovery.candidate(next);
                if(combined!=null){next=combined;validated=NativeAuthoritySavedData.loadStrict(next);}
            }
            if(validated==null||!validated.healthy())throw new IllegalStateException("composed DC-DC recovery did not validate: "+(validated==null?"ambiguous records":validated.failure()));
            // Do not silently replace a malformed historical checkpoint via fallback.
            try(var initial=EmbeddedGridSavedData.load(next.getCompound("Initial"))){
                if(initial.quarantined())throw new IllegalStateException("DC-DC rescue initial checkpoint invalid: "+initial.error());
            }
            Path backup=path.resolveSibling(path.getFileName()+".before-dcdc-rescue-"+UUID.randomUUID()+".bak");
            Files.copy(path,backup);
            try(var channel=java.nio.channels.FileChannel.open(backup,StandardOpenOption.WRITE)){channel.force(true);}
            validated.setDirty();
            // Use the existing verified atomic file writer; do not expose repaired
            // authority until the new checkpoint is durably saved.
            validated.save(path.toFile());
            if(validated.isDirty())throw new IOException("DC-DC rescue checkpoint write failed");
            com.mojang.logging.LogUtils.getLogger().warn("IED DC-DC rescue completed; original saved at {}",backup);
            return validated;
        }catch(IOException|RuntimeException|LinkageError ex){
            if(validated!=null)validated.close();
            com.mojang.logging.LogUtils.getLogger().error("IED DC-DC rescue refused; original authority retained",ex);
            return NativeAuthoritySavedData.loadStrict(original);
        }
    }
}
