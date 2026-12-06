package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Comparative backend only; never loaded by native network packets. */
final class LegacyPanelDispatch implements LabNetwork.LegacyPanel {
    @Override public CompoundTag read(BlockEntity be){
        CompoundTag data;
        if(be instanceof ProgrammableSourceEntity s)data=s.panelData();
        else if(be instanceof LeadChargerEntity charger)data=charger.panelData();
        else if(be instanceof LabDeviceEntity d)data=d.panelData();
        else if(be instanceof TransformerEntity tx)data=tx.panelData();
        else if(be instanceof GridEntity g)data=g.panelData();
        else if(be instanceof SupervisorEntity s)data=s.panelData();
        else if(be instanceof PhaseEntity phase)data=phase.panelData();
        else if(be instanceof ConverterEntity converter)data=converter.panelData();
        else if(be instanceof ProtectionEntity protection)data=protection.panelData();
        else if(be instanceof TeslaEntity tesla)data=tesla.panelData();

        else return null;
        return data;
    }
    @Override public void apply(BlockEntity be,CompoundTag t,ServerPlayer p){
        if(be instanceof ProgrammableSourceEntity s){
                        boolean ac=t.getBoolean("ac");double v=t.getDouble("volts");
                        s.configure(new SourceSettings(t.getBoolean("enabled"),ac?0:v,ac?v:0,ac?t.getDouble("hz"):0,
                            ac?t.getDouble("phase"):0,t.getDouble("resistance"),t.getDouble("trip")));
                    }else if(be instanceof LeadChargerEntity charger)charger.configure(t);
                    else if(be instanceof LabDeviceEntity d){if(d.deviceKind().battery())d.configureBattery(t,p);else d.configure(t.getDouble("value"),t.getDouble("resistance"));}
                    else if(be instanceof TransformerEntity tx)tx.configure(t.getDouble("p"),t.getDouble("s"));
                    else if(be instanceof PhaseEntity phase)phase.configure(t);
                    else if(be instanceof ConverterEntity converter)converter.configure(t);
                    else if(be instanceof ProtectionEntity protection)protection.configure(t);
                    else if(be instanceof TeslaEntity tesla)tesla.configure(t);
                    else if(be instanceof SupervisorEntity s){if(t.getBoolean("select"))s.selectCore(t);else s.configure(t.getDouble("p"),t.getDouble("s"));}
                    else if(be instanceof GridEntity g)g.command(t.getBoolean("closed"),t.getBoolean("reset"),t.getDouble("limit"));
    }
}
