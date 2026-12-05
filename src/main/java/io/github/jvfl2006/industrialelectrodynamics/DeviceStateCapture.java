package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

/** Shared device snapshot encoding for admission and migration. Never capture a stale loaded view over an owned native graph. */
final class DeviceStateCapture {
    private DeviceStateCapture(){}
    static CompoundTag capture(IedElectricBlockEntity e,CompoundTag previous){
        var t=new CompoundTag();if(e instanceof TeslaEntity tesla)tesla.writeTeslaState(t);else if(e instanceof LeadChargerEntity charger)charger.writeChargerState(t);else if(e instanceof ProgrammableSourceEntity s)s.writeSourceState(t);else if(e instanceof GridEntity g){if(g.gridKind()==GridKind.GROUND&&g.getLevel() instanceof ServerLevel level)g.refreshGroundSample(level);g.writeGridState(t);}else if(e instanceof PhaseEntity p)p.writePhaseState(t);else if(e instanceof TransformerEntity tr)tr.writeTransformerState(t);else if(e instanceof ConverterEntity c)c.writeConverterState(t);else if(e instanceof ProtectionEntity p)p.writeProtectionState(t);else ((LabDeviceEntity)e).writeDeviceState(t);
        var f=PersistentGridFootprint.of(e);var status=f.verify(e.getLevel());
        boolean verified=status==PersistentGridFootprint.Status.COMPLETE;
        if(!verified&&status==PersistentGridFootprint.Status.UNLOADED&&previous!=null&&previous.getBoolean("IEDFootprintVerified")){
            try{verified=f.equals(PersistentGridFootprint.read(previous));}catch(IllegalArgumentException ignored){}
        }
        if(e instanceof TransformerEntity tr&&tr.modular()&&(tr.coreFootprint()==null||tr.design()==null))verified=false;
        t.put("IEDFootprint",f.write());t.putBoolean("IEDFootprintVerified",verified);
        if(previous!=null&&previous.getBoolean("IEDStructureInvalidated"))t.putBoolean("IEDStructureInvalidated",true);
        return t;
    }
}
