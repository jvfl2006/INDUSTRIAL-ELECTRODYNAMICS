package io.github.jvfl2006.industrialelectrodynamics.ics;

/**
 * Pure numeric RTTY decoder. Channels may carry arbitrary strings and objects,
 * so nothing nonnumeric ever becomes a 'good' process measurement.
 */
public final class IcsRadioNumber {
    public record Reading(long tick,double value){}
    private IcsRadioNumber(){}

    public static Reading decode(long now,long sourceTick,Object raw){
        if(now<0||sourceTick<0||sourceTick>now
                ||now-sourceTick>IcsSignalBus.STALE_AFTER_TICKS||raw==null)return null;
        try{
            String text=String.valueOf(raw);
            if(text.isBlank()||text.length()>48)return null;
            double value=Double.parseDouble(text.trim());
            return Double.isFinite(value)?new Reading(sourceTick,value):null;
        }catch(RuntimeException ignored){return null;}
    }
}
