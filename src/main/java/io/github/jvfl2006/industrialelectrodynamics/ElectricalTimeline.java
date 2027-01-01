package io.github.jvfl2006.industrialelectrodynamics;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.function.Consumer;
import java.util.zip.GZIPOutputStream;

/** Bounded, opt-in observer. Samples actual solver microsteps, never drives the solver. */
final class ElectricalTimeline {
    static final int TICKS=200;
    static final long MAX_ROWS=1_000_000;
    private final BufferedWriter writer;
    private final Path file;
    private final Consumer<String> completed;
    private final int durationTicks;
    private int ticks;
    private long rows;
    private boolean closed;
    ElectricalTimeline(Path file,Consumer<String> completed) throws IOException {
        this(file,completed,TICKS);
    }
    ElectricalTimeline(Path file,Consumer<String> completed,int durationTicks) throws IOException {
        if(durationTicks<1||durationTicks>3600)throw new IllegalArgumentException("recording ticks must be 1..3600");
        this.durationTicks=durationTicks;
        this.file=file;this.completed=completed;
        writer=new BufferedWriter(new OutputStreamWriter(new GZIPOutputStream(Files.newOutputStream(file)),StandardCharsets.UTF_8),65536);
        line("IED TIMELINE v2 | "+durationTicks+" simulation ticks | samples are observations, not validated conservation proofs");
        line("S tick island attempt substep dt_s valid converged residual iterations device type position | signed SI values");
        line("Relative time within tick = (substep+1)*dt_s; attempt 0 original, attempt 1 retry.");
    }
    synchronized boolean closed(){return closed;}
    synchronized boolean lastTick(){return ticks>=durationTicks-1;}
    synchronized void line(String s){
        if(closed)return;
        try{
            writer.write(s);writer.newLine();
            if(++rows>=MAX_ROWS)finish("PARTIAL: row capacity reached");
        }catch(IOException|RuntimeException ex){finish("PARTIAL: "+ex);}
    }
    synchronized void tickEnd(long tick,String status){
        if(closed)return;
        line("TICK_END "+tick+" "+status);
        if(!closed&&(ticks%20)==0){
            try{writer.flush();}catch(IOException ignored){}
        }
        if(++ticks>=durationTicks)finish("COMPLETE");
    }
    synchronized void finish(String reason){
        if(closed)return;closed=true;
        String status=reason;
        try{writer.write("END "+reason+" ticks="+ticks+" rows="+rows);writer.newLine();writer.flush();writer.close();}
        catch(IOException|RuntimeException ex){status="PARTIAL: "+ex;}
        try{completed.accept(status+" | "+file.toAbsolutePath());}
        catch(RuntimeException ex){com.mojang.logging.LogUtils.getLogger().warn("IED timeline notification failed",ex);}
    }
}
