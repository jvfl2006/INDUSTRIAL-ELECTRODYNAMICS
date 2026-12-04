package io.github.jvfl2006.industrialelectrodynamics.nativegrid;

import io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile;
import io.github.jvfl2006.industrialelectrodynamics.physics.PersistentSourceModel;
import io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings;
import java.io.*;
import java.util.UUID;

/** Versioned, validated, standalone snapshot. Restore never consults chunks or block entities. */
public final class NativeGridCodec {
    private NativeGridCodec(){}
    private static final int MAGIC=0x49454447,VERSION=1,MAX_COUNT=1_000_000,MAX_BYTES=128*1024*1024;
    private static void id(DataOutputStream out,UUID id)throws IOException{out.writeLong(id.getMostSignificantBits());out.writeLong(id.getLeastSignificantBits());}
    private static UUID id(DataInputStream in)throws IOException{return new UUID(in.readLong(),in.readLong());}
    private static int count(DataInputStream in)throws IOException{
        int n=in.readInt();if(n<0||n>MAX_COUNT)throw new IOException("Invalid record count");return n;
    }
    public static byte[] write(NativeGrid grid){
        try{
            var bytes=new ByteArrayOutputStream();
            try(var out=new DataOutputStream(bytes)){
                out.writeInt(MAGIC);out.writeInt(VERSION);
                var terminals=grid.terminals();out.writeInt(terminals.size());
                for(var t:terminals){id(out,t.id());var p=t.point();out.writeDouble(p.x());out.writeDouble(p.y());out.writeDouble(p.z());}
                var cables=grid.cables();out.writeInt(cables.size());
                for(var c:cables){id(out,c.id());id(out,c.a());id(out,c.b());out.writeUTF(c.profile().name());out.writeDouble(c.temperature());out.writeBoolean(c.insulationFailed());out.writeBoolean(c.conductorFailed());out.writeDouble(c.joules());}
                var loads=grid.loads();out.writeInt(loads.size());
                for(var r:loads){id(out,r.id());id(out,r.a());id(out,r.b());out.writeDouble(r.resistance());}
                var sources=grid.sources();out.writeInt(sources.size());
                for(var s:sources){
                    id(out,s.id());id(out,s.a());id(out,s.b());var x=s.state();var cfg=x.settings();
                    out.writeBoolean(cfg.enabled());out.writeDouble(cfg.dc());out.writeDouble(cfg.rms());out.writeDouble(cfg.hz());out.writeDouble(cfg.phaseDegrees());out.writeDouble(cfg.resistance());out.writeDouble(cfg.tripAmps());
                    out.writeBoolean(x.tripped());out.writeDouble(x.angle());out.writeDouble(x.deliveredJ());out.writeDouble(x.internalLossJ());
                }
            }
            if(bytes.size()>MAX_BYTES)throw new IllegalStateException("Native grid snapshot too large");
            return bytes.toByteArray();
        }catch(IOException ex){throw new IllegalStateException("Native grid write",ex);}
    }
    public static NativeGrid read(byte[] bytes){
        if(bytes==null||bytes.length>MAX_BYTES)throw new IllegalArgumentException("Native grid snapshot size");
        try(var in=new DataInputStream(new ByteArrayInputStream(bytes))){
            if(in.readInt()!=MAGIC||in.readInt()!=VERSION)throw new IOException("Unsupported native grid schema");
            var g=new NativeGrid();
            int n=count(in);
            for(int i=0;i<n;i++)g.addTerminal(new NativeGrid.Terminal(id(in),new CableGeometry.Point(in.readDouble(),in.readDouble(),in.readDouble())));
            n=count(in);
            for(int i=0;i<n;i++)g.addCable(new NativeGrid.Cable(id(in),id(in),id(in),CableProfile.valueOf(in.readUTF()),in.readDouble(),in.readBoolean(),in.readBoolean(),in.readDouble()));
            n=count(in);
            for(int i=0;i<n;i++)g.addLoad(new NativeGrid.Load(id(in),id(in),id(in),in.readDouble()));
            n=count(in);
            for(int i=0;i<n;i++){
                var id=id(in);var a=id(in);var b=id(in);
                var cfg=new SourceSettings(in.readBoolean(),in.readDouble(),in.readDouble(),in.readDouble(),in.readDouble(),in.readDouble(),in.readDouble());
                var state=new PersistentSourceModel.Snapshot(cfg,in.readBoolean(),in.readDouble(),in.readDouble(),in.readDouble());
                g.addSource(new NativeGrid.Source(id,a,b,state));
            }
            if(in.read()!=-1)throw new IOException("Trailing native grid bytes");
            return g;
        }catch(IOException|IllegalArgumentException ex){throw new IllegalArgumentException("Invalid native grid snapshot",ex);}
    }
}
