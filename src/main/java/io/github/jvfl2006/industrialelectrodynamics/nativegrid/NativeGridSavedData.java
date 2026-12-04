package io.github.jvfl2006.industrialelectrodynamics.nativegrid;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import com.mojang.logging.LogUtils;

/** Forge storage adapter. This dimension owns logical cables and branches, never chunks. */
public final class NativeGridSavedData extends SavedData {
    private static final String KEY="ied_native_grid_v1";
    private NativeGrid grid;
    private final CompoundTag quarantined;
    private boolean fault;
    private NativeGridSavedData(NativeGrid g,CompoundTag bad){grid=g;quarantined=bad;}
    public static NativeGridSavedData open(ServerLevel level){
        if(!level.getServer().isSameThread())throw new IllegalStateException("Native grid requires server thread");
        return level.getDataStorage().computeIfAbsent(NativeGridSavedData::load,()->new NativeGridSavedData(new NativeGrid(),null),KEY);
    }
    static NativeGridSavedData load(CompoundTag tag){
        try{
            if(!tag.contains("NativeGrid",7))throw new IllegalArgumentException("Missing native grid payload");
            var grid=NativeGridCodec.read(tag.getByteArray("NativeGrid"));
            LogUtils.getLogger().info("IED native grid restored {} cables, {} sources, {} loads",grid.cables().size(),grid.sources().size(),grid.loads().size());
            return new NativeGridSavedData(grid,null);
        }catch(IllegalArgumentException ex){
            LogUtils.getLogger().error("IED native grid quarantined; no simulation",ex);
            return new NativeGridSavedData(null,tag.copy());
        }
    }
    public boolean available(){return quarantined==null&&!fault;}
    public NativeGrid grid(){if(!available())throw new IllegalStateException("Native grid unavailable");return grid;}
    public void replace(NativeGrid next){grid();grid=next;setDirty();}
    public void step(){
        if(!available()||grid.terminals().isEmpty())return;
        try{grid.tick();setDirty();}
        catch(RuntimeException ex){fault=true;LogUtils.getLogger().error("IED native grid suspended after solver fault",ex);}
    }
    @Override public CompoundTag save(CompoundTag tag){
        if(quarantined!=null)return quarantined.copy();
        tag.putByteArray("NativeGrid",NativeGridCodec.write(grid));return tag;
    }
}
