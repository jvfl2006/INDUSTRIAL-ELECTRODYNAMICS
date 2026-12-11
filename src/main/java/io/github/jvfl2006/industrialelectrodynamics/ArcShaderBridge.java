package io.github.jvfl2006.industrialelectrodynamics;

import java.lang.reflect.Method;
import java.lang.reflect.Field;
import com.mojang.logging.LogUtils;

/** No hard shader dependency; method handles are resolved once, active/shadow
 * state is queried live on the render thread. Oculus 1.8.0 public Iris API and
 * OptiFine 1.20.1 I5 public configuration were checked in supplied binaries. */
final class ArcShaderBridge {
    enum State { NATIVE, ENHANCED, SHADOW }
    private interface Probe { boolean active() throws ReflectiveOperationException; boolean shadow() throws ReflectiveOperationException; }
    private static Probe probe;
    private static boolean initialized, broken;
    private static State previous=State.NATIVE;
    private ArcShaderBridge(){}
    static State state(){
        if(!initialized){initialized=true;probe=find();}
        if(probe==null||broken)return State.NATIVE;
        try{
            State current=probe.shadow()?State.SHADOW:probe.active()?State.ENHANCED:State.NATIVE;
            if(current!=State.SHADOW&&previous!=current){previous=current;LogUtils.getLogger().info("IED arc visual pipeline: {}",current);}
            return current;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){
            broken=true;LogUtils.getLogger().warn("IED shader probe failed; preserving native arc renderer",e);return State.NATIVE;
        }
    }
    private static Probe find(){
        try{
            Class<?> api=Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object instance=api.getMethod("getInstance").invoke(null);
            Method active=api.getMethod("isShaderPackInUse"),shadow=api.getMethod("isRenderingShadowPass");
            return new Probe(){public boolean active() throws ReflectiveOperationException{return Boolean.TRUE.equals(active.invoke(instance));}
                public boolean shadow() throws ReflectiveOperationException{return Boolean.TRUE.equals(shadow.invoke(instance));}};
        }catch(ClassNotFoundException ignored){}
        catch(ReflectiveOperationException|RuntimeException|LinkageError e){LogUtils.getLogger().warn("IED Oculus shader API unavailable",e);}
        try{
            Class<?> cfg=Class.forName("net.optifine.Config"),shaders=Class.forName("net.optifine.shaders.Shaders");
            Method active=cfg.getMethod("isShaders");Field shadow=shaders.getField("isShadowPass");
            return new Probe(){public boolean active() throws ReflectiveOperationException{return Boolean.TRUE.equals(active.invoke(null));}
                public boolean shadow() throws ReflectiveOperationException{return shadow.getBoolean(null);}};
        }catch(ClassNotFoundException ignored){}
        catch(ReflectiveOperationException|RuntimeException|LinkageError e){LogUtils.getLogger().warn("IED OptiFine shader API unavailable",e);}
        return null;
    }
}
