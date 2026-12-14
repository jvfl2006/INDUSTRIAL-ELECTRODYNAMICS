package io.github.jvfl2006.industrialelectrodynamics.ics;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.fml.ModList;

/**
 * Public opt-in telemetry API for independently compiled IED-ICS integrations.
 *
 * Providers are deliberately read-only. Never expose a generic actuator
 * interface, serializable raw command payload or HBM radio-channel forwarding.
 * A provider plugin must validate target ownership and may supply values ONLY
 * from its authoritative source, never estimates or fabricated zero readings.
 */
public final class IcsExternalTelemetryRegistry {
    public record Signal(double value,String unit){
        public Signal {
            if(!Double.isFinite(value)||unit==null||unit.length()>24)
                throw new IllegalArgumentException("ICS external signal");
        }
    }
    public interface Provider {
        /** Lowercase ID such as "hbm_ror", not a Java class name. */
        String id();
        /** Required loaded mod ID, e.g. "hbm_m"; empty for generic adapters. */
        String requiredModId();
        /** Return empty for an unsupported target. Maximum 32 metrics each. */
        Map<String,Signal> read(ServerLevel level,BlockPos pos,BlockEntity entity);
    }

    private static final CopyOnWriteArrayList<Provider> PROVIDERS = new CopyOnWriteArrayList<>();
    private IcsExternalTelemetryRegistry(){}

    public static synchronized void register(Provider provider) {
        Objects.requireNonNull(provider,"provider");
        String id=Objects.requireNonNull(provider.id(),"provider id");
        String mod=Objects.requireNonNull(provider.requiredModId(),"provider mod");
        if(!id.matches("[a-z][a-z0-9_]{0,15}") ||
            !mod.isEmpty()&&!mod.matches("[a-z][a-z0-9_]{0,31}"))
            throw new IllegalArgumentException("ICS external provider identifiers");
        if(PROVIDERS.size()>=32 || PROVIDERS.stream().anyMatch(existing->existing.id().equals(id)))
            throw new IllegalArgumentException("ICS duplicate/overcapacity external provider");
        PROVIDERS.add(provider);
    }

    public static List<String> providers() {
        return PROVIDERS.stream().map(Provider::id).toList();
    }

    public static void observe(ServerLevel level,BlockPos position) {
        if(PROVIDERS.isEmpty()||!level.getServer().isSameThread())return;
        var chunk=level.getChunkSource().getChunkNow(position.getX()>>4,position.getZ()>>4);
        if(chunk==null)return;
        var entity=chunk.getBlockEntity(position);
        if(entity==null || entity.isRemoved())return;
        long tick=level.getGameTime();
        IcsSignalBus bus=IcsServerTelemetry.bus(level);
        for(var provider:PROVIDERS) {
            if(!provider.requiredModId().isEmpty() &&
                    !ModList.get().isLoaded(provider.requiredModId()))continue;
            Map<String,Signal> values;
            try { values=provider.read(level,position,entity); }
            catch(RuntimeException|LinkageError ex) {
                // An incompatible optional mod must not destroy this world.
                continue;
            }
            if(values==null || values.isEmpty() || values.size()>32)continue;
            for(var e:values.entrySet()){
                String metric=e.getKey();
                Signal signal=e.getValue();
                if(metric==null||signal==null||!metric.matches("[a-z][a-z0-9_]{0,23}"))continue;
                if(("external_"+provider.id()+"_"+metric).length()>48)continue;
                bus.publish(IcsServerTelemetry.key(level,position,"external_"+provider.id()+"_"+metric),
                        tick,signal.value(),signal.unit());
            }
        }
    }
}
