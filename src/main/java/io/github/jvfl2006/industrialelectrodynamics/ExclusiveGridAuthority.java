package io.github.jvfl2006.industrialelectrodynamics;

import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;

/** Exclusive, bounded maintenance takeover. Never mutates the frozen legacy
 * graph. A successful native solve suppresses the legacy tick even if a
 * subsequent step fails. No automatic persistent activation on restart. */
final class ExclusiveGridAuthority implements AutoCloseable {
    enum Phase { LEGACY, REQUESTED, NATIVE, COMPLETE, ABORTED }
    private Phase phase=Phase.LEGACY;
    private EmbeddedGridSavedData nativeData;
    private long blockedTick=Long.MIN_VALUE,legacyTick=Long.MIN_VALUE;
    private int remaining,substeps,solved;
    private String detail="";
    private CompoundTag initial,result;
    void request(int ticks,int steps){
        if(phase==Phase.REQUESTED||phase==Phase.NATIVE)throw new IllegalStateException("authority trial already requested");
        if(ticks<1||ticks>200||steps<1||steps>256)throw new IllegalArgumentException("trial bounds 1-200 ticks and 1-256 substeps");
        release();phase=Phase.REQUESTED;remaining=ticks;substeps=steps;solved=0;initial=result=null;detail="";
    }
    /** Called exactly at the existing legacy world's preTick entry point.
     * Return true to cancel that legacy tick. Repeated calls at one tick
     * cannot advance either solver again. */
    boolean intercept(long tick,Supplier<CompoundTag> prepare,Runnable verify,boolean heatEnabled){
        if(blockedTick==tick||legacyTick==tick)return true;
        if(tick<Math.max(blockedTick,legacyTick))throw new IllegalArgumentException("world clock moved backwards");
        if(phase!=Phase.REQUESTED&&phase!=Phase.NATIVE){legacyTick=tick;return false;}
        try{
            verify.run();
            if(phase==Phase.REQUESTED){
                initial=Objects.requireNonNull(prepare.get()).copy();
                nativeData=EmbeddedGridSavedData.load(initial);
                if(nativeData.quarantined())throw new IllegalStateException(nativeData.error());
                if(!initial.equals(nativeData.save(new CompoundTag())))throw new IllegalStateException("native restore changed checkpoint");
                phase=Phase.NATIVE;
            }
        }catch(RuntimeException|LinkageError ex){
            abort("preflight: "+ex.getMessage());legacyTick=tick;return false;
        }
        // The exclusion fence is raised BEFORE touching the native solver.
        blockedTick=tick;
        try{
            nativeData.grid().tick(tick,substeps,heatEnabled);
            if(!nativeData.grid().allIslandsConvergedLastTick())throw new IllegalStateException("one or more native islands did not converge");
            nativeData.topologyChanged();
            solved++;remaining--;result=nativeData.save(new CompoundTag());
            if(remaining==0){phase=Phase.COMPLETE;detail="bounded exclusive solve completed; legacy resumes next tick";}
        }catch(RuntimeException|LinkageError ex){abort("native solve: "+ex.getMessage());}
        return true;
    }
    void invalidate(String reason){if(phase==Phase.NATIVE||phase==Phase.COMPLETE)abort(reason);}
    void cancel(String reason){if(phase==Phase.REQUESTED||phase==Phase.NATIVE)abort(reason);}
    private void abort(String reason){phase=Phase.ABORTED;detail=reason;remaining=0;release();}
    private void release(){if(nativeData!=null){var data=nativeData;nativeData=null;data.close();}}
    boolean suppressed(long tick){return blockedTick==tick;}
    boolean requested(){return phase==Phase.REQUESTED||phase==Phase.NATIVE;}
    Phase phase(){return phase;}
    int solved(){return solved;}
    int remaining(){return remaining;}
    String detail(){return detail;}
    CompoundTag initial(){return initial==null?null:initial.copy();}
    CompoundTag result(){return result==null?null:result.copy();}
    EmbeddedPermanentGrid activeGrid(long tick){return suppressed(tick)&&nativeData!=null?nativeData.grid():null;}
    void retire(long tick){if(!requested()&&!suppressed(tick))release();}
    @Override public void close(){release();}
}
