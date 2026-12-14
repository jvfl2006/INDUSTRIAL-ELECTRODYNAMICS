package io.github.jvfl2006.industrialelectrodynamics.ics;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.ModList;

/**
 * Optional readout of the OFFICIAL HBM Modernized 0.3.0-beta.2 RBMK console.
 * Fails closed if the target, binary API, world, or reactor origin is missing.
 * Reads only the existing HBM 15x15 console snapshot: no new reactor scans,
 * no force-loading chunks, no raw radio commands and no HBM class dependency.
 */
public final class IcsHbmRbmkPanel {
    private static final String NAME="com.hbm_m.blockentity.machines.MachineRbmkConsoleBlockEntity";
    private static volatile Binding binding;
    private static volatile boolean initialized;
    private record Binding(Class<?> console,Field origin,Field columns,Field type,Field data,
                           Field screenTypes,Field screenText,Method apply){}

    private IcsHbmRbmkPanel(){}

    private static Binding binding(ClassLoader loader){
        if(initialized)return binding;
        synchronized(IcsHbmRbmkPanel.class){
            if(!initialized){
                try{
                    Class<?> owner=Class.forName(NAME,false,loader);
                    Field columns=owner.getField("columns");
                    Class<?> columnClass=columns.getType().getComponentType();
                    Field type=columnClass.getField("type");
                    Field data=columnClass.getField("data");
                    Field origin=owner.getField("reactorOrigin");
                    Field screens=owner.getField("screenTypes");
                    Field texts=owner.getField("screenText");
                    Method apply=owner.getMethod("handleControl",
                            ServerLevel.class,int.class,double.class,int.class,int[].class);
                    if(origin.getType()==BlockPos.class && data.getType()==CompoundTag.class
                            &&screens.getType().isArray()&&texts.getType()==String[].class
                            &&columns.getType().isArray())
                        binding=new Binding(owner,origin,columns,type,data,screens,texts,apply);
                }catch(ReflectiveOperationException|LinkageError|RuntimeException ignored){}
                initialized=true;
            }
        }
        return binding;
    }

    private static Object loaded(ServerLevel world,BlockPos pos,Binding api){
        var chunk=world.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
        if(chunk==null)return null;
        var entity=chunk.getBlockEntity(pos);
        return entity!=null&&!entity.isRemoved()&&api.console().isInstance(entity)?entity:null;
    }
    /** Fast availability probe; does NOT serialize the 225-cell array for ordinary monitor polling. */
    public static boolean available(ServerLevel world,BlockPos pos){
        if(!world.getServer().isSameThread()||!ModList.get().isLoaded("hbm_m"))return false;
        Binding api=binding(IcsHbmRbmkPanel.class.getClassLoader());
        if(api==null)return false;
        try{
            Object target=loaded(world,pos,api);
            return target!=null&&api.origin().get(target) instanceof BlockPos;
        }catch(ReflectiveOperationException|RuntimeException ignored){return false;}
    }

    /** Only send a compact bounded (<=225 cells) snapshot to the player viewing this panel. */
    public static CompoundTag snapshot(ServerLevel world,BlockPos consolePos){
        var packet=new CompoundTag();
        packet.putBoolean("available",false);
        if(!world.getServer().isSameThread()||!ModList.get().isLoaded("hbm_m"))
            return packet;
        Binding api=binding(IcsHbmRbmkPanel.class.getClassLoader());
        if(api==null)return packet;
        try{
            var target=loaded(world,consolePos,api);
            if(target==null||!(api.origin().get(target) instanceof BlockPos))return packet;
            Object raw=api.columns().get(target);
            if(!(raw instanceof Object[] columns)||columns.length!=225)return packet;
            packet.putBoolean("available",true);
            packet.putInt("gridSize",15);
            packet.putLong("sourceTick",world.getGameTime());
            var cells=new ListTag();
            for(int index=0;index<225;index++){
                var c=new CompoundTag();
                Object column=columns[index];
                if(column!=null){
                    Object type=api.type().get(column);
                    Object data=api.data().get(column);
                    if(type!=null&&data instanceof CompoundTag nbt){
                        c.putString("type",String.valueOf(type).substring(0,Math.min(32,String.valueOf(type).length())));
                        for(String name:new String[]{"heat","maxHeat","c_heat","c_maxHeat","level",
                                "enrichment","xenon","moderated","indicator","lid"}){
                            if(nbt.contains(name,99)){
                                double v=nbt.getDouble(name);
                                if(Double.isFinite(v))c.putDouble(name,v);
                            }else if(nbt.contains(name,1))c.putBoolean(name,nbt.getBoolean(name));
                        }
                    }
                }
                cells.add(c);
            }
            packet.put("cells",cells);
            var screenTypes=api.screenTypes().get(target);
            var texts=api.screenText().get(target);
            if(screenTypes instanceof Object[] types&&texts instanceof String[] captions){
                var pages=new ListTag();
                for(int i=0;i<Math.min(6,Math.min(types.length,captions.length));i++){
                    var page=new CompoundTag();
                    page.putString("type",types[i]==null?"NONE":String.valueOf(types[i]));
                    String value=captions[i]==null?"":captions[i];
                    page.putString("caption",value.substring(0,Math.min(80,value.length())));
                    pages.add(page);
                }
                packet.put("screens",pages);
            }
            return packet;
        }catch(ReflectiveOperationException|LinkageError|RuntimeException ignored){
            return new CompoundTag();
        }
    }

    /**
     * HBM's existing console controller; only its documented actions:
     * 0=manual rod level (selected index), 1=AZ-5, 3=cycle screen type.
     *
     * The original HBM network endpoint checks player distance <=20 blocks.
     * Our bridge applies the SAME restriction and additionally requires OP2.
     * Call existing HBM console logic, never manipulate reactor fields.
     */
    public static void operate(ServerPlayer player,BlockPos pos,String operation,
                               int index,double target,boolean icsPermission){
        if(!icsPermission||player.isSpectator()
                ||player.distanceToSqr(pos.getX(),pos.getY(),pos.getZ())>400.0
                ||!player.serverLevel().getWorldBorder().isWithinBounds(pos)
                ||!ModList.get().isLoaded("hbm_m"))
            throw new IllegalArgumentException("HBM console operation denied");
        var level=player.serverLevel();
        Binding api=binding(IcsHbmRbmkPanel.class.getClassLoader());
        if(api==null)throw new IllegalArgumentException("HBM beta.2 console API unavailable");
        try{
            Object console=loaded(level,pos,api);
            if(console==null||!(api.origin().get(console) instanceof BlockPos))
                throw new IllegalArgumentException("HBM console missing or reactor not linked");
            int code;
            int val=0;
            int[] selection=new int[0];
            if("rbmkAz5".equals(operation))code=1;
            else if("rbmkScreen".equals(operation)){
                if(index<0||index>=6)throw new IllegalArgumentException("Invalid screen index");
                code=3;val=index;
            }else if("rbmkRod".equals(operation)){
                if(index<0||index>=225||!Double.isFinite(target)||target<0||target>1)
                    throw new IllegalArgumentException("Invalid rod target");
                Object[] cols=(Object[])api.columns().get(console);
                if(cols==null||cols.length!=225||cols[index]==null
                        ||!"CONTROL".equals(String.valueOf(api.type().get(cols[index]))))
                    throw new IllegalArgumentException("Selection is not a control-rod column");
                code=0;selection=new int[]{index};
            }else throw new IllegalArgumentException("Unknown HBM console operation");
            api.apply().invoke(console,level,code,target,val,selection);
        }catch(ReflectiveOperationException|LinkageError ex){
            throw new IllegalArgumentException("HBM console API call was rejected",ex);
        }
    }
}
