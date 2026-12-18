package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import io.github.jvfl2006.industrialelectrodynamics.physics.WindingGeometry;
/** Internal finite contact branches are derived from verified persistent winding
 * identities. They are not inventory cables and cannot be selected by a player. */
final class NativeWindingTopology {
 private NativeWindingTopology(){}
 static Set<UUID> members(CompoundTag root){
  var n=root.getCompound("IEDSupervisor");var result=new LinkedHashSet<UUID>();
  if(!n.getBoolean("formed")||!n.getBoolean("bound"))return result;
  for(var tag:n.getList("coils",10)){var c=(CompoundTag)tag;for(var value:c.getList("members",10)){var m=(CompoundTag)value;if(!m.hasUUID("id")||!result.add(m.getUUID("id")))throw new IllegalArgumentException("duplicate or invalid winding member");}}
  return result;
 }
 static List<NativeEarthTopology.Contact> contacts(Map<UUID,EmbeddedPermanentGrid.Device> devices){
  var result=new ArrayList<NativeEarthTopology.Contact>();var claimed=new HashSet<UUID>();
  for(var d:devices.values()){
   if(!d.type().equals("supervisor"))continue;var n=d.state().getCompound("IEDSupervisor");
   if(!n.getBoolean("formed")||!n.getBoolean("bound"))continue;
   var coils=n.getList("coils",10);if(coils.size()<2||coils.size()>16)throw new IllegalArgumentException("invalid bound windings");
   for(int j=0;j<coils.size();j++){
    var c=coils.getCompound(j);var ms=c.getList("members",10);
    if(ms.size()!=c.getInt("sections")||ms.isEmpty())throw new IllegalArgumentException("invalid member count");
    for(var value:ms){
     var m=(CompoundTag)value;if(!m.hasUUID("id"))throw new IllegalArgumentException("missing coil identity");
     UUID id=m.getUUID("id");var spec=devices.get(id);
     if(!claimed.add(id)||spec==null||!spec.type().equals(c.getBoolean("secondary")?"coil:secondary":"coil:primary")||spec.position()!=m.getLong("pos"))
      throw new IllegalArgumentException("invalid or multiply claimed winding member");
    }
    if(!n.getBoolean("insulationTripped")){
     result.add(new NativeEarthTopology.Contact(new EmbeddedPermanentGrid.Terminal(d.id(),2*j),new EmbeddedPermanentGrid.Terminal(ms.getCompound(0).getUUID("id"),0)));
     result.add(new NativeEarthTopology.Contact(new EmbeddedPermanentGrid.Terminal(d.id(),2*j+1),new EmbeddedPermanentGrid.Terminal(ms.getCompound(ms.size()-1).getUUID("id"),1)));
    }
   }
  }return List.copyOf(result);
 }
 static Set<UUID> claimsExcept(EmbeddedPermanentGrid grid,UUID owner){
  var claimed=new HashSet<UUID>();
  for(var d:grid.deviceSpecs())if(d.type().equals("supervisor")&&!d.id().equals(owner))claimed.addAll(members(d.state()));
  return Set.copyOf(claimed);
 }
 static boolean claimedByAnother(EmbeddedPermanentGrid grid,UUID owner,UUID member){
  return claimsExcept(grid,owner).contains(member);
 }
 static int capacity(CompoundTag coil){
  var cells=coil.getIntArray("windingCells");
  if(coil.contains("windingCells")&&cells.length!=coil.getInt("sections"))throw new IllegalArgumentException("invalid winding volume payload");
  return WindingGeometry.volumeCapacity(coil.getInt("sections"),cells);
 }
 static int configuredTurns(CompoundTag supervisor,CompoundTag coil){
  if(coil.contains("turnsOverride")){
   if(!coil.contains("turnsOverride",3))throw new IllegalArgumentException("invalid winding override");
   return coil.getInt("turnsOverride");
  }
  return supervisor.getInt(coil.getBoolean("secondary")?"s":"p");
 }
 static Map<UUID,Integer> visualTurns(Collection<EmbeddedPermanentGrid.Device> devices){
  var turns=new HashMap<UUID,Integer>();
  for(var d:devices){
   if(!d.type().equals("supervisor"))continue;var n=d.state().getCompound("IEDSupervisor");
   if(!n.getBoolean("formed")||!n.getBoolean("bound"))continue;
   for(var tag:n.getList("coils",10)){
    var c=(CompoundTag)tag;var ms=c.getList("members",10);if(ms.isEmpty())continue;
    int value=WindingGeometry.visualCellTurns(configuredTurns(n,c),ms.size(),c.getIntArray("windingCells"));
    for(int j=0;j<ms.size();j++)turns.putIfAbsent(ms.getCompound(j).getUUID("id"),value);
   }
  }return Map.copyOf(turns);
 }
 static int turns(EmbeddedPermanentGrid grid,UUID member){
  for(var d:grid.deviceSpecs()){
   if(!d.type().equals("supervisor"))continue;var n=d.state().getCompound("IEDSupervisor");
   if(!n.getBoolean("formed")||!n.getBoolean("bound"))continue;
   for(var tag:n.getList("coils",10)){var c=(CompoundTag)tag;var ms=c.getList("members",10);for(int j=0;j<ms.size();j++)if(ms.getCompound(j).getUUID("id").equals(member))return WindingGeometry.visualCellTurns(configuredTurns(n,c),ms.size(),c.getIntArray("windingCells"));}
  }return 100;
 }
}
