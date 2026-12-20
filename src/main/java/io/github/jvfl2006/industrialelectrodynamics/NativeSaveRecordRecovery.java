package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.nbt.*;

/** Recover only unambiguous structural faults. Never invent missing device state,
 * choose between conflicting identities, or touch inventory/FE receipts. */
final class NativeSaveRecordRecovery {
    private NativeSaveRecordRecovery(){}
    static CompoundTag candidate(CompoundTag original){
        if(original.getInt("Schema")!=1||!"NATIVE".equals(original.getString("Owner"))||
           !original.hasUUID("Generation")||!original.contains("Grid",10)||!original.contains("Initial",10)||
           !original.contains("TotalTicks",4)||original.getLong("TotalTicks")<0)return null;
        var next=original.copy();var graph=next.getCompound("Grid");
        if(graph.getInt("Schema")!=EmbeddedPermanentGrid.SCHEMA||
           !(graph.get("Devices") instanceof ListTag devices)||!(graph.get("Cables") instanceof ListTag cables)||
           (!devices.isEmpty()&&devices.getElementType()!=Tag.TAG_COMPOUND)||
           (!cables.isEmpty()&&cables.getElementType()!=Tag.TAG_COMPOUND))return null;
        var archive=new ListTag();
        if(next.get("RecoveryEvidence") instanceof ListTag previous&&(previous.isEmpty()||previous.getElementType()==Tag.TAG_COMPOUND))
            archive=previous.copy();
        else if(next.contains("RecoveryEvidence"))record(archive,"RecoveryEvidence","previous format",next.get("RecoveryEvidence"));
        int start=archive.size();
        var blocked=new LinkedHashSet<UUID>();
        if(next.contains("RecoveryBlockedDevices")){
            if(!(next.get("RecoveryBlockedDevices") instanceof ListTag ids))return null;
            for(var entry:ids)blocked.add(NbtUtils.loadUUID(entry));
        }
        var kept=new ListTag();var byId=new LinkedHashMap<UUID,CompoundTag>();var terminalCounts=new HashMap<UUID,Integer>();
        var positions=new HashSet<Long>();
        for(var entry:devices){
            var t=(CompoundTag)entry;
            if(!t.hasUUID("Id"))return null; // no safe way to fence an unknown identity
            UUID id=t.getUUID("Id");var prior=byId.putIfAbsent(id,t);
            if(prior!=null){
                if(!prior.equals(t))return null;
                record(archive,"Devices","identical duplicate",t);continue;
            }
            if("dc_dc:COMPACT".equals(t.getString("Type"))||"dc_dc:INDUSTRIAL".equals(t.getString("Type")))return null; // dedicated rescue owns this compatibility case
            boolean valid=t.contains("Pos",4)&&t.contains("Type",8)&&t.contains("State",10);
            int count=0;
            if(valid)try{count=EmbeddedPersistentGridDevice.terminals(t.getString("Type"));valid=count>=1&&count<=32;if(valid)EmbeddedPersistentGridDevice.create(t.getString("Type"),t.getCompound("State").copy());}
            catch(IllegalArgumentException|NoSuchElementException ex){valid=false;}
            if(!valid){blocked.add(id);record(archive,"Devices","invalid type or required state",t);continue;}
            if(blocked.contains(id))return null;
            if(!NativeCableJunction.TYPE.equals(t.getString("Type"))&&!positions.add(t.getLong("Pos")))return null;
            kept.add(t.copy());terminalCounts.put(id,count);
        }
        if(kept.isEmpty()&&!devices.isEmpty())return null;
        graph.put("Devices",kept);
        var keptCables=new ListTag();var seen=new HashMap<UUID,CompoundTag>();var removedCables=new LinkedHashSet<UUID>();
        for(var entry:cables){
            var t=(CompoundTag)entry;if(!t.hasUUID("Id"))return null;UUID id=t.getUUID("Id");
            var prior=seen.putIfAbsent(id,t);if(prior!=null){
                if(!prior.equals(t))return null;
                record(archive,"Cables","identical duplicate",t);continue;
            }
            boolean valid=t.hasUUID("A")&&t.hasUUID("B")&&t.contains("ATerm",3)&&t.contains("BTerm",3)&&t.contains("R",6);
            if(valid){
                var a=t.getUUID("A");var b=t.getUUID("B");int at=t.getInt("ATerm"),bt=t.getInt("BTerm");double resistance=t.getDouble("R");
                valid=at>=0&&at<terminalCounts.getOrDefault(a,0)&&bt>=0&&bt<terminalCounts.getOrDefault(b,0)&&
                    !(a.equals(b)&&at==bt)&&Double.isFinite(resistance)&&resistance>0;
            }
            if(valid)keptCables.add(t.copy());
            else{removedCables.add(id);record(archive,"Cables","invalid endpoint or resistance",t);}
        }
        graph.put("Cables",keptCables);
        // Suspension is historical, not a permanent operational lock. Archive
        // all old numerical markers when restoring an otherwise invalid save.
        for(String key:List.of("NumericallySuspended","NumericalDiagnostics"))
            if(graph.contains(key)){record(archive,key,"historical metadata",graph.get(key));graph.remove(key);}
        var retired=new LinkedHashSet<UUID>();
        if(next.contains("RetiredCables")){
            var raw=next.get("RetiredCables");
            if(raw instanceof ListTag list){
                for(var entry:list)try{retired.add(NbtUtils.loadUUID(entry));}
                catch(RuntimeException ex){record(archive,"RetiredCables","invalid entry",entry);}
            }else record(archive,"RetiredCables","invalid list",raw);
        }
        retired.addAll(removedCables);
        var retiredList=new ListTag();for(var id:retired)retiredList.add(NbtUtils.createUUID(id));
        if(!retiredList.isEmpty()||next.contains("RetiredCables"))next.put("RetiredCables",retiredList);
        if(next.contains("RetiredMasters")){
            var raw=next.get("RetiredMasters");var clean=new ListTag();
            if(raw instanceof ListTag list){
                for(var entry:list)try{
                    if(!(entry instanceof CompoundTag t))throw new IllegalArgumentException("not a master");
                    NativeRetiredMaster.read(t);clean.add(t.copy());
                }catch(RuntimeException ex){record(archive,"RetiredMasters","invalid entry",entry);}
            }else record(archive,"RetiredMasters","invalid list",raw);
            next.put("RetiredMasters",clean);
        }
        if(archive.size()==start)return null;
        next.put("RecoveryEvidence",archive);
        var blockedList=new ListTag();for(var id:blocked)blockedList.add(NbtUtils.createUUID(id));
        next.put("RecoveryBlockedDevices",blockedList);
        return next;
    }
    private static void record(ListTag archive,String area,String reason,Tag raw){
        var item=new CompoundTag();item.putString("Area",area);item.putString("Reason",reason);item.put("Record",raw.copy());archive.add(item);
    }
}
