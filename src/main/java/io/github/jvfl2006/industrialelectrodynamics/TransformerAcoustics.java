package io.github.jvfl2006.industrialelectrodynamics;

import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import io.github.jvfl2006.industrialelectrodynamics.physics.CoreMagnetics;

/** Presentation-only acoustic model. Relative game loudness, not calibrated dB/SPL.
 * An AC voltage drives the core hum even without secondary load; DC alone does not.
 * The sample is referenced to nominal 60 Hz electrical / 120 Hz mechanical hum.
 */
final class TransformerAcoustics {
    static final CompoundTag SILENT_TAG=new CompoundTag();
    record Tone(float volume,float pitch,float roughness){}
    static final Tone SILENT=new Tone(0,1,0);
    private TransformerAcoustics(){}
    private static double clamp(double x,double lo,double hi){return Math.max(lo,Math.min(hi,x));}
    static double acRms(double rms,double mean){
        if(!Double.isFinite(rms)||!Double.isFinite(mean)||rms<=0)return 0;
        double ratio=clamp(Math.abs(mean)/rms,0,1);
        return rms*Math.sqrt(Math.max(0,1-ratio*ratio));
    }
    static Tone tone(double hz,double fluxDensity,double loadAmps,int cells,boolean saturated){
        if(!Double.isFinite(hz)||!Double.isFinite(fluxDensity)||!Double.isFinite(loadAmps)||hz<=0||fluxDensity<=0)return SILENT;
        double excitation=clamp(fluxDensity/CoreMagnetics.SATURATION_TESLA,0,3);
        // Bounded perceptual mix: core deformation approximately scales with B²;
        // winding force increases with current, with logarithmic audio compression.
        double core=0.36*Math.pow(Math.min(excitation,1.4),1.6);
        double load=0.07*Math.log1p(Math.abs(loadAmps)/10)*Math.min(1,excitation);
        double scale=clamp(0.65+0.20*Math.log1p(Math.max(1,cells)),0.75,2);
        double rough=clamp((excitation-.75)/.65,0,1);
        if(saturated)rough=Math.max(rough,.75);
        double gain=clamp((core+load+.13*rough)*scale,0,1);
        return new Tone((float)gain,(float)clamp(hz/60,.5,2),(float)rough);
    }
    private static double flux(double volts,double hz,int turns,double area){
        if(!Double.isFinite(volts)||!Double.isFinite(hz)||!Double.isFinite(area)||hz<=0||turns<=0||area<=0)return 0;
        return volts/(4.44*hz*turns*area);
    }
    static CompoundTag snapshot(CompoundTag panel,BlockPos origin){return snapshot(panel,origin,0);}
    static CompoundTag snapshot(CompoundTag panel,BlockPos origin,double fallbackHz){
        if(!panel.getBoolean("formed")||panel.getBoolean("insulationTripped")||panel.getBoolean("numericalSuspended"))return new CompoundTag();
        double hz=0,b=0,load=0;int cells=1;
        if(panel.getString("kind").equals("supervisor")){
            cells=Math.max(1,panel.getInt("volumeCells"));
            double lanes=panel.contains("fluxAreaLanes",99)?panel.getDouble("fluxAreaLanes"):Math.max(1,panel.getInt("minimumLanes"));
            double area=lanes*(panel.getInt("geometryScale")==1?CoreMagnetics.METRIC_AREA_PER_LANE:.004);
            for(var entry:panel.getList("coils",10)){
                var coil=(CompoundTag)entry;
                if(!coil.getBoolean("measured"))continue;
                double f=coil.getDouble("hz"),v=acRms(coil.getDouble("vrms"),coil.getDouble("vdc"));
                if(!Double.isFinite(f)||f<=0)f=fallbackHz;
                double density=flux(v,f,coil.getInt("turns"),area);
                if(density>b){b=density;hz=f;}
                if(Double.isFinite(coil.getDouble("irms")))load=Math.max(load,Math.abs(coil.getDouble("irms")));
            }
        }else if(panel.getString("kind").equals("transformer")){
            double area=panel.getDouble("area");
            if(panel.getBoolean("modular"))cells=Math.max(1,2*(panel.getInt("width")+panel.getInt("height"))-4);
            for(String prefix:new String[]{"p","s"}){
                if(!panel.getBoolean(prefix+"measured"))continue;
                double f=panel.getDouble(prefix+"f"),v=panel.getDouble(prefix+"v");
                if(!Double.isFinite(f)||f<=0)f=fallbackHz;
                double density=flux(v,f,panel.getInt("n"+prefix),area);
                if(density>b){b=density;hz=f;}
                if(Double.isFinite(panel.getDouble(prefix+"i")))load=Math.max(load,Math.abs(panel.getDouble(prefix+"i")));
            }
        }
        var tone=tone(hz,b,load,cells,panel.getBoolean("saturated"));
        if(tone.volume()<.001f)return new CompoundTag();
        var tag=new CompoundTag();
        tag.putDouble("frequency",hz);tag.putFloat("volume",tone.volume());tag.putFloat("pitch",tone.pitch());tag.putFloat("roughness",tone.roughness());
        var positions=new ArrayList<Long>();
        if(panel.contains("root",4)){
            var root=BlockPos.of(panel.getLong("root"));
            // Bounded distributed emission, independent of where the controller sits.
            for(String key:new String[]{"path","reinforcements","windingExtensions"}){
                ListTag parts=panel.getList(key,10);
                int stride=Math.max(1,(parts.size()+63)/64);
                for(int i=0;i<parts.size();i+=stride){
                    var cell=parts.getCompound(i);
                    positions.add(root.offset(cell.getInt("x"),cell.getInt("y"),cell.getInt("z")).asLong());
                }
            }
        }
        if(positions.isEmpty())positions.add(origin.asLong());
        tag.putLongArray("positions",positions.stream().mapToLong(Long::longValue).toArray());
        return tag;
    }
}
