package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.LeviathanPartEntity;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** A/B/A with the same terrain path, camera, world, shader configuration and animation state. */
@Mod.EventBusSubscriber(modid = IndustrialElectrodynamics.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class LeviathanTerrainSmoke {
    private static final boolean ENABLED = "1".equals(System.getenv("IED_LEVIATHAN_TERRAIN_BENCH"));
    private static final boolean SHADER = Boolean.parseBoolean(System.getenv("IED_SHADER_ACTIVE"));
    private static final int MACHINES = Integer.parseInt(System.getenv().getOrDefault("IED_LEVIATHAN_BENCH_COUNT", "1"));
    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();
    private static final Set<UUID> OWNERS = new HashSet<>();
    private static final ArrayList<Long> TIMES = new ArrayList<>();
    private static final String[] VARIANTS = {"buffered", "oculus-vbo", "buffered-recheck"};
    private static final List<Scene> SCENES = SHADER && MACHINES == 1
        && !Boolean.parseBoolean(System.getenv("IED_LEVIATHAN_SHADOW_PROOF"))
        ? List.of(Scene.values()) : List.of(Scene.CLOSED_STOPPED);
    private static int phase, age, settle, warm, variant, sceneIndex;
    private static long previous, settledBuilds, settledInvalidations;
    private static LeviathanOculusCache.Counts cacheStart;
    private static LeviathanMeshRenderer.BerCounts berStart;
    private static boolean measured;

    private enum Scene {
        CLOSED_STOPPED("closed-stopped", false, false, false),
        CLOSED_RUNNING("closed-running", false, true, false),
        OPEN_STOPPED("open-stopped", true, false, false),
        OPEN_RUNNING("open-running", true, true, false),
        MAINTENANCE("maintenance", false, false, true);

        final String label;
        final boolean open, running, maintenance;

        Scene(String label, boolean open, boolean running, boolean maintenance) {
            this.label = label;
            this.open = open;
            this.running = running;
            this.maintenance = maintenance;
        }
    }

    static boolean enabled() {
        return ENABLED;
    }

    private static Scene scene() {
        return SCENES.get(sceneIndex);
    }

    static double visualRpm(LeviathanPartEntity e) {
        return ENABLED && scene().running ? 180 : e.visualRpm();
    }

    static double visualOpening(LeviathanPartEntity e) {
        return ENABLED && scene().running ? 0.72 : e.visualOpening();
    }

    static boolean visualMaintenance(LeviathanPartEntity e) {
        return (ENABLED && scene().maintenance) || e.visualMaintenance();
    }

    static void observe(UUID owner) {
        if (ENABLED && owner != null) {
            if (OWNERS.add(owner) && scene().open) LeviathanMeshRenderer.setInspection(owner, "all");
        }
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalStateException(message);
    }

    private static boolean shaderActive() throws ReflectiveOperationException {
        for (String name : List.of("net.irisshaders.iris.api.v0.IrisApi", "net.coderbot.iris.api.v0.IrisApi")) {
            try {
                Class<?> type = Class.forName(name);
                Object api = type.getMethod("getInstance").invoke(null);
                return Boolean.TRUE.equals(type.getMethod("isShaderPackInUse").invoke(api));
            } catch (ClassNotFoundException ignored) {
                // A shader-free Forge client is a supported fixture.
            }
        }
        return false;
    }

    private static void start(int next) {
        variant = next;
        LeviathanOculusCache.setEnabled(variant == 1);
        TIMES.clear();
        previous = 0;
        warm = 0;
        measured = false;
        phase = 2;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (!ENABLED || event.phase != TickEvent.Phase.END || phase == 9) return;
        var mc = Minecraft.getInstance();
        try {
            check(++age < 18000, "timeout phase=" + phase + " owners=" + OWNERS.size());
            if (phase == 0) {
                if (mc.getOverlay() != null || mc.screen == null || ++settle < 40) return;
                ConnectScreen.startConnecting(new TitleScreen(), mc, ServerAddress.parseString("127.0.0.1:25571"),
                    new ServerData("Leviathan render benchmark", "127.0.0.1:25571", false), false);
                phase = 1;
                settle = 0;
                return;
            }
            check(!(mc.screen instanceof DisconnectedScreen), "client disconnected");
            if (mc.level == null || mc.player == null) return;
            mc.getToasts().clear();
            if (phase == 1 && OWNERS.size() >= MACHINES && ++settle >= 100) {
                check(shaderActive() == SHADER, "unexpected shader state");
                if (LeviathanTerrainRenderer.enabled() != SHADER) LeviathanTerrainRenderer.toggle();
                start(0);
            }
        } catch (Exception ex) {
            stop(mc, ex);
        }
    }

    @SubscribeEvent
    public static void frame(TickEvent.RenderTickEvent event) {
        if (!ENABLED || event.phase != TickEvent.Phase.END || phase != 2) return;
        var mc = Minecraft.getInstance();
        try {
            long now = System.nanoTime();
            long elapsed = previous == 0 ? 0 : now - previous;
            previous = now;
            if (++warm <= 100) return;
            if (!measured) {
                if (LeviathanTerrainRenderer.queued() != 0) {
                    check(warm < 1800, "terrain did not stabilize");
                    return;
                }
                if (SHADER && !scene().open && !scene().maintenance && MACHINES > 0) {
                    check(LeviathanTerrainRenderer.activeSections() > 0 && LeviathanTerrainRenderer.terrainQueries() > 0,
                        "terrain pipeline not used for closed geometry");
                }
                settledBuilds = LeviathanTerrainRenderer.builds();
                settledInvalidations = LeviathanTerrainRenderer.invalidations();
                cacheStart = LeviathanOculusCache.counts();
                berStart = LeviathanMeshRenderer.berCounts();
                measured = true;
                return;
            }
            if (elapsed > 0) TIMES.add(elapsed);
            if (TIMES.size() < (scene() == Scene.CLOSED_STOPPED ? 240 : 90)) return;
            check(shaderActive() == SHADER, "shader state changed during benchmark");
            report();
            Screenshot.grab(mc.gameDirectory, "leviathan-" + scene().label + "-" + VARIANTS[variant] + ".png",
                mc.getMainRenderTarget(), msg -> LOG.info("Leviathan screenshot: {}", msg.getString()));
            if (variant < 2) {
                start(variant + 1);
                return;
            }
            if (sceneIndex + 1 < SCENES.size()) {
                sceneIndex++;
                OWNERS.forEach(owner -> LeviathanMeshRenderer.setInspection(owner, scene().open ? "all" : ""));
                start(0);
                return;
            }
            LOG.info("IED_LEVIATHAN_TERRAIN_BENCH_PASS machines={} shaders={}", MACHINES, SHADER);
            phase = 9;
            mc.stop();
        } catch (Exception ex) {
            stop(mc, ex);
        }
    }

    private static void report() {
        var sorted = TIMES.stream().sorted().toList();
        int samples = sorted.size();
        double mean = sorted.stream().mapToLong(Long::longValue).average().orElseThrow();
        long p50 = percentile(sorted, 0.50);
        long cacheUploads = LeviathanOculusCache.counts().uploads() - cacheStart.uploads();
        long rebuilds = LeviathanTerrainRenderer.builds() - settledBuilds;
        long invalidations = LeviathanTerrainRenderer.invalidations() - settledInvalidations;
        var cache = LeviathanOculusCache.counts();
        var ber = LeviathanMeshRenderer.berCounts();
        long mainDraws = cache.mainDraws() - cacheStart.mainDraws();
        long shadowDraws = cache.shadowDraws() - cacheStart.shadowDraws();
        String scene = scene().label;
        String mode = VARIANTS[variant];
        LOG.info("IED_LEVIATHAN_TERRAIN_BENCH scene={} variant={} machines={} fps_mean={} fps_median={} p50_ms={} p95_ms={} p99_ms={} max_ms={}",
            scene, mode, MACHINES, 1e9 / mean, 1e9 / p50, p50 / 1e6, percentile(sorted, 0.95) / 1e6,
            percentile(sorted, 0.99) / 1e6, sorted.get(samples - 1) / 1e6);
        LOG.info("IED_LEVIATHAN_STABILITY scene={} variant={} frames_over_100ms={} frames_over_500ms={} frames_over_1000ms={} rebuilds={} invalidations={} uploads={}",
            scene, mode, over(sorted, 100), over(sorted, 500), over(sorted, 1000), rebuilds, invalidations, cacheUploads);
        LOG.info("IED_LEVIATHAN_SUBMISSIONS scene={} variant={} vbo_main_draws={} vbo_shadow_draws={} vbo_vertices={} vbo_bytes={} hits={} misses={} ber_batches={} ber_static_quads={} ber_animated_quads={} ber_cpu_ms={}",
            scene, mode, mainDraws, shadowDraws, (cache.quads() - cacheStart.quads()) * 4, cache.bytes(),
            cache.hits() - cacheStart.hits(), cache.misses() - cacheStart.misses(),
            ber.batches() - berStart.batches(), ber.staticQuads() - berStart.staticQuads(),
            ber.animatedQuads() - berStart.animatedQuads(), (ber.nanos() - berStart.nanos()) / 1e6);
        check(rebuilds == 0 && invalidations == 0, "geometry or chunks rebuilt after warm-up");
        if (variant == 1 && SHADER && MACHINES > 0) {
            check(mainDraws > 0, "Oculus persistent path never rendered in the main pass");
            check(cacheUploads == 0, "immutable Oculus buffers reuploaded after warm-up");
        } else {
            check(mainDraws == 0 && shadowDraws == 0, "Oculus persistent path rendered outside the enabled fixture");
        }
    }

    private static long percentile(List<Long> sorted, double quantile) {
        return sorted.get((int) Math.ceil(sorted.size() * quantile) - 1);
    }

    private static long over(List<Long> sorted, long millis) {
        return sorted.stream().filter(time -> time > millis * 1_000_000).count();
    }

    private static void stop(Minecraft mc, Exception ex) {
        LOG.error("IED_LEVIATHAN_TERRAIN_BENCH_FAIL", ex);
        phase = 9;
        mc.stop();
    }
}
