package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Compatibility for original HBM 0.3.0-beta.2 universal/box fluid ducts.
 *
 * Thin FluidDuctBlockEntity already attaches a ForgeFluidHandlerAdapter to a
 * neighboring IFluidHandler. PaintableDuctBlockEntity (the large BoxDuct pipe)
 * creates only its native node, and its block shape requires IFluidConnectorMK2.
 * This bridge registers that SAME official HBM adapter for the ONE actual IED
 * inlet/outlet Forge capability. No HBM class is linked or redistributed.
 *
 * Adapters never hold a second tank or move fluids themselves. FluidNet executes
 * the original Forge handler, retaining the shared-exhaust anti-duplication lease.
 */
public final class IedHbmBoxDuctBridge {
    private record HbmApi(Class<?> boxPipe, Method fluidType,
                          Constructor<?> forgeAdapter, Method subscribe, Method provide) {}
    private record Link(Level world, BlockPos pipePos, Fluid fluid, Object adapter) {}

    private static volatile HbmApi api;
    private static volatile boolean attempted;
    private static final Map<LeviathanPartEntity,Link> links =
        Collections.synchronizedMap(new WeakHashMap<>());

    private IedHbmBoxDuctBridge() {}

    static boolean accepts(LeviathanBlueprint.Part role,Direction machineSide,SteamGrade grade) {
        if(role==null||machineSide==null||grade==null) return false;
        return role==LeviathanBlueprint.Part.INLET && machineSide==Direction.UP
                && grade!=SteamGrade.SPENT
            || role==LeviathanBlueprint.Part.EXHAUST && machineSide==Direction.DOWN;
    }

    private static SteamGrade grade(Fluid fluid) {
        if(fluid==null) return null;
        var id=ForgeRegistries.FLUIDS.getKey(fluid);
        if(id==null) return null;
        for(var g:SteamGrade.values()) if(g.fluidId().equals(id.toString())) return g;
        return null;
    }

    private static HbmApi api() {
        if(attempted) return api;
        synchronized(IedHbmBoxDuctBridge.class) {
            if(attempted) return api;
            try {
                if(ModList.get().isLoaded("hbm_m")) {
                    ClassLoader loader=IedHbmBoxDuctBridge.class.getClassLoader();
                    Class<?> pipe=Class.forName(
                        "com.hbm_m.blockentity.network.BoxDuctBlockEntities$Pipe",false,loader);
                    Class<?> adapter=Class.forName(
                        "com.hbm_m.api.fluids.ForgeFluidHandlerAdapter",false,loader);
                    api=new HbmApi(pipe,pipe.getMethod("getFluidType"),
                        adapter.getConstructor(Level.class,BlockPos.class,Direction.class,Fluid.class),
                        adapter.getMethod("trySubscribe",Fluid.class,Level.class,BlockPos.class,Direction.class),
                        adapter.getMethod("tryProvide",Fluid.class,Level.class,BlockPos.class,Direction.class));
                }
            } catch(ReflectiveOperationException|LinkageError|RuntimeException ignored) {
                // An unsupported HBM version must not crash an IED-only world.
                api=null;
            }
            attempted=true;
            return api;
        }
    }

    private static Fluid type(HbmApi hbm,BlockEntity boxPipe) {
        if(boxPipe==null||!hbm.boxPipe().isInstance(boxPipe)) return null;
        try {
            Object value=hbm.fluidType().invoke(boxPipe);
            return value instanceof Fluid fluid?fluid:null;
        } catch(ReflectiveOperationException|RuntimeException ignored) {return null;}
    }

    /**
     * Called only when the original HBM box model asks whether one side joins
     * an IED machine. A visual connection is allowed only on a real fluid port,
     * for a compatible HBM steam grade and the corresponding Forge face.
     */
    public static boolean connects(BlockGetter world,BlockPos boxPos,Direction fromBoxToMachine) {
        if(world==null||boxPos==null||fromBoxToMachine==null)return false;
        HbmApi hbm=api();
        if(hbm==null)return false;
        BlockEntity neighbor=world.getBlockEntity(boxPos.relative(fromBoxToMachine));
        if(!(neighbor instanceof LeviathanPartEntity part) || !part.visualFormed())return false;
        Direction machineSide=fromBoxToMachine.getOpposite();
        Fluid fluid=type(hbm,world.getBlockEntity(boxPos));
        if(!accepts(part.role(),machineSide,grade(fluid)))return false;
        return part.getCapability(ForgeCapabilities.FLUID_HANDLER,machineSide).isPresent();
    }

    /**
     * A box duct never creates Forge adapters itself. Subscribe/provide the
     * same HBM adapter the thin duct uses, from the actual loaded machine port.
     * Only upward admission and downward exhaust are accepted.
     */
    public static void tick(ServerLevel world,LeviathanPartEntity part) {
        if(world==null||part==null||!part.visualFormed())return;
        Direction side=switch(part.role()) {
            case INLET -> Direction.UP;
            case EXHAUST -> Direction.DOWN;
            default -> null;
        };
        if(side==null)return;
        HbmApi hbm=api();
        if(hbm==null)return;
        BlockPos pipePos=part.getBlockPos().relative(side);
        if(!world.hasChunkAt(pipePos)){links.remove(part);return;}
        Fluid fluid=type(hbm,world.getBlockEntity(pipePos));
        if(!accepts(part.role(),side,grade(fluid))
           ||!part.getCapability(ForgeCapabilities.FLUID_HANDLER,side).isPresent()){
            links.remove(part);return;
        }
        try {
            Link cached=links.get(part);
            if(cached==null||cached.world()!=world
                ||!cached.pipePos().equals(pipePos)||cached.fluid()!=fluid){
                Object adapter=hbm.forgeAdapter().newInstance(world,part.getBlockPos(),side,fluid);
                cached=new Link(world,pipePos,fluid,adapter);
                links.put(part,cached);
            }
            // These calls register an HBM network endpoint; they do not
            // simulate any extra tank or execute a second fluid transfer.
            hbm.subscribe().invoke(cached.adapter(),fluid,world,pipePos,side);
            hbm.provide().invoke(cached.adapter(),fluid,world,pipePos,side);
        } catch(ReflectiveOperationException|LinkageError|RuntimeException ignored) {
            links.remove(part);
        }
    }
}
