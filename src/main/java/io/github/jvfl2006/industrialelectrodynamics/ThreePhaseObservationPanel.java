package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
/** Read-only Minecraft snapshot; no new circuit, source, settings or retained measurements. */
final class ThreePhaseObservationPanel {
    private ThreePhaseObservationPanel(){}
    static CompoundTag project(CompoundTag source,boolean suspended){
        var result=new CompoundTag();var rows=new ListTag();result.put("phases",rows);
        if(suspended){result.putString("status","suspended");return result;}
        if(!"phase".equals(source.getString("kind"))||source.getBoolean("board")){
            result.putString("status","unsupported");return result;
        }
        var incoming=source.getList("phases",10);
        boolean complete=incoming.size()==3;
        for(int i=0;i<3;i++){
            var row=new CompoundTag();var p=i<incoming.size()?incoming.getCompound(i):new CompoundTag();
            if(p.getBoolean("measured")&&p.contains("vrms",99)&&p.contains("irms",99)&&
                Double.isFinite(p.getDouble("vrms"))&&Double.isFinite(p.getDouble("irms"))){
                row.putBoolean("measured",true);row.putDouble("vrms",p.getDouble("vrms"));row.putDouble("irms",p.getDouble("irms"));
            }else complete=false;
            rows.add(row);
        }
        result.putString("status",complete?"measured":"pending");return result;
    }
}
