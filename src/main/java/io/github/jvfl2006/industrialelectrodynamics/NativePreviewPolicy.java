package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.fml.loading.FMLEnvironment;

/** Native-only gameplay; test fixtures have independent development-only guards.
 * This candidate is intended for new worlds, not importing old PG installations. */
final class NativePreviewPolicy {
    private NativePreviewPolicy(){}
    static boolean permitted(ServerLevel level){return true;}
    static boolean freshRegistration(){return true;}
    static boolean fresh(ServerLevel level){return true;}
    static boolean clientSmokeEnabled(){
        return "5".equals(System.getenv("IED_AUTHORITY_SMOKE"))&&"1".equals(System.getenv("IED_CABLE_CLIENT_SMOKE"))&&!FMLEnvironment.production;
    }
    static boolean clientSmoke(ServerLevel level){
        return clientSmokeEnabled()&&level==level.getServer().overworld()&&level.getServer().isDedicatedServer()
            &&"ied_cable_client_smoke_world".equals(level.getServer().getWorldData().getLevelName());
    }
    static boolean freshRestart(){
        return "4".equals(System.getenv("IED_AUTHORITY_SMOKE"))||"2".equals(System.getenv("IED_NORMAL_WORLD_FIXTURE"));
    }
    static boolean freshFixture(ServerLevel level){
        if(FMLEnvironment.production||level!=level.getServer().overworld()||!level.getServer().isDedicatedServer())return false;
        var name=level.getServer().getWorldData().getLevelName();
        var mode=System.getenv("IED_AUTHORITY_SMOKE");
        var normal=System.getenv("IED_NORMAL_WORLD_FIXTURE");
        return (("3".equals(mode)||"4".equals(mode))&&"ied_authority_fresh_world".equals(name))
            ||(mode==null&&("1".equals(normal)||"2".equals(normal))&&"ied_native_normal_world".equals(name));
    }
}
