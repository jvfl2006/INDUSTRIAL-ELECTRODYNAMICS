package io.github.jvfl2006.industrialelectrodynamics;

import java.util.UUID;

/** Shared persistent device identity. No electrical backend is needed to identify a loaded IED view. */
final class DeviceIdentity {
    private DeviceIdentity(){}
    static String type(IedElectricBlockEntity e){
        if(e instanceof ProgrammableSourceEntity)return "source";
        if(e instanceof LeadChargerEntity)return "lead_charger";
        if(e instanceof TeslaEntity)return "tesla";
        if(e instanceof PhaseEntity p)return "phase:"+p.kind().name();
        if(e instanceof TransformerEntity t)return "transformer:"+(t.modular()?"modular":"compact");
        if(e instanceof ConverterEntity c)return "converter:"+c.kind().name();
        if(e instanceof ProtectionEntity p)return "protection:"+p.kind().name();
        if(e instanceof GridEntity g)return "grid:"+g.gridKind().name();
        if(e instanceof LabDeviceEntity d){
            var k=d.deviceKind();
            if(k.resistive()||k.passive()||k.battery()||k.meter())return k.name();
        }
        return null;
    }
    static boolean matchesView(IedElectricBlockEntity e,UUID id,String kind){return !e.isRemoved()&&kind.equals(type(e))&&id.equals(token(e));}
    static UUID token(IedElectricBlockEntity e){if(e instanceof TeslaEntity tesla)return tesla.persistentGridToken();if(e instanceof LeadChargerEntity charger)return charger.persistentGridToken();if(e instanceof ProgrammableSourceEntity s)return s.persistentGridToken();if(e instanceof GridEntity g)return g.persistentGridToken();if(e instanceof PhaseEntity p)return p.persistentGridToken();if(e instanceof TransformerEntity t)return t.persistentGridToken();if(e instanceof ConverterEntity c)return c.persistentGridToken();if(e instanceof ProtectionEntity p)return p.persistentGridToken();return ((LabDeviceEntity)e).persistentGridToken();}
}
