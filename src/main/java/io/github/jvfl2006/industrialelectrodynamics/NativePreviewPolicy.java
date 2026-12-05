package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.server.level.ServerLevel;

/** Preserve the disposable-world guard without linking the native runtime to
 * the legacy fixture class. This is not the eventual production activation policy. */
final class NativePreviewPolicy {
    private NativePreviewPolicy(){}
    static boolean permitted(ServerLevel level){
        var mode=System.getenv("IED_AUTHORITY_SMOKE");
        return migrated(level,mode)||fresh(level);
    }
    private static boolean migrated(ServerLevel level,String mode){
        return ("1".equals(mode)||"2".equals(mode))&&level==level.getServer().overworld()
            &&level.getServer().isDedicatedServer()&&"ied_authority_smoke_world".equals(level.getServer().getWorldData().getLevelName());
    }
    static boolean freshRegistration(){
        return ("3".equals(System.getenv("IED_AUTHORITY_SMOKE"))||freshRestart())&&net.minecraftforge.fml.loading.FMLEnvironment.dist==net.minecraftforge.api.distmarker.Dist.DEDICATED_SERVER;
    }
    static boolean freshRestart(){return "4".equals(System.getenv("IED_AUTHORITY_SMOKE"));}
    static boolean fresh(ServerLevel level){
        return ("3".equals(System.getenv("IED_AUTHORITY_SMOKE"))||freshRestart())&&level==level.getServer().overworld()
            &&level.getServer().isDedicatedServer()&&"ied_authority_fresh_world".equals(level.getServer().getWorldData().getLevelName());
    }
}
