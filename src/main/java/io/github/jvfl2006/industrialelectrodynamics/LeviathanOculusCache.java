package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraftforge.fml.ModList;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.lwjgl.opengl.GL30C;

import io.github.jvfl2006.industrialelectrodynamics.LeviathanChunkMeshPlan.Group;

/** Experimental rigid meshes using the Oculus entity vertex format and its current render program. */
final class LeviathanOculusCache {
    private static final long MAX_BYTES = 96L << 20;
    private static final long FRAME_UPLOAD_BYTES = 3L << 20;
    private static final int MAX_ENTRIES = 512;
    private static final String IRIS = "net.irisshaders.iris.";
    private static final String PACK = "ComplementaryReimagined_r5.9.3";
    private static final LinkedHashMap<Key, Entry> CACHE = new LinkedHashMap<>(64, 0.75f, true);
    private static final Matrix4f MODEL_VIEW = new Matrix4f();
    private static boolean enabled = Boolean.getBoolean("ied.leviathan.oculusVbo");
    private static Binding bindings;
    private static boolean unavailable, failed, shadow;
    private static Object pipeline;
    private static BufferBuilder builder;
    private static long bytes, frameUploadBytes, hits, misses, uploads, mainDraws, shadowDraws, quads;
    private static boolean active;

    private record Key(List<Group> groups, int light, int overlay, int entity, int blockEntity, int item) {}
    private record Entry(VertexBuffer buffer, long bytes) {}

    record Counts(long hits, long misses, long uploads, long mainDraws, long shadowDraws, long quads, long bytes) {}

    private LeviathanOculusCache() {}

    static void setEnabled(boolean value) {
        enabled = value;
        if (!value) clear();
    }

    static Counts counts() {
        return new Counts(hits, misses, uploads, mainDraws, shadowDraws, quads, bytes);
    }

    /** Probe once per frame. The render dispatcher supplies material IDs at each submission. */
    static void beginFrame() {
        frameUploadBytes = 0;
        active = false;
        if (!enabled || unavailable || failed) return;
        try {
            if (bindings == null) {
                ModList mods = ModList.get();
                if (!version(mods, "oculus", "1.8.0") || !version(mods, "embeddium", "0.3.31+mc1.20.1")
                    || mods.isLoaded("optifine")) {
                    unavailable = true;
                    return;
                }
                bindings = new Binding();
            }
            String pack = (String) bindings.packName.invoke(null);
            Object next = pack != null && (pack.equals(PACK) || pack.equals(PACK + ".zip"))
                && Boolean.TRUE.equals(bindings.packActive.invoke(bindings.api)) ? bindings.pipeline() : null;
            if (next != pipeline) {
                clear();
                pipeline = next;
            }
            active = pipeline != null;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            fail(ex);
        }
    }

    static boolean shadowPass() {
        return shadow;
    }

    static void updatePass() {
        shadow = false;
        if (!active) return;
        try {
            shadow = Boolean.TRUE.equals(bindings.shadowActive.invoke(bindings.api));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            fail(ex);
        }
    }

    static void clear() {
        if (!RenderSystem.isOnRenderThread()) {
            RenderSystem.recordRenderCall(LeviathanOculusCache::clear);
            return;
        }
        for (Entry entry : CACHE.values()) entry.buffer().close();
        CACHE.clear();
        bytes = 0;
    }

    private static void fail(Throwable error) {
        if (!failed) com.mojang.logging.LogUtils.getLogger().warn(
            "IED Leviathan Oculus buffers disabled; retaining the buffered renderer", error);
        failed = true;
        active = false;
        clear();
    }

    private static boolean version(ModList mods, String mod, String expected) {
        return mods.getModContainerById(mod).filter(container ->
            expected.equals(container.getModInfo().getVersion().toString())).isPresent();
    }

    static Scope open(RenderType type) {
        if (!active || !RenderSystem.isOnRenderThread()) return null;
        try {
            return new Scope(type);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            fail(ex);
            return null;
        }
    }

    static final class Scope implements AutoCloseable {
        private final RenderType type;
        private final Object currentPipeline = pipeline;
        private final Object previousPhase;
        private final ShaderInstance previousShader = RenderSystem.getShader();
        private final int drawFramebuffer = GL30C.glGetInteger(GL30C.GL_DRAW_FRAMEBUFFER_BINDING);
        private final int readFramebuffer = GL30C.glGetInteger(GL30C.GL_READ_FRAMEBUFFER_BINDING);
        private final int entity, blockEntity, item;
        private final ShaderInstance shader;

        Scope(RenderType type) throws ReflectiveOperationException {
            this.type = type;
            previousPhase = bindings.getPhase.invoke(currentPipeline);
            entity = (int) bindings.entity.invoke(bindings.state);
            blockEntity = (int) bindings.blockEntity.invoke(bindings.state);
            item = (int) bindings.item.invoke(bindings.state);
            try {
                bindings.setPhase.invoke(currentPipeline, bindings.blockPhase);
                type.setupRenderState();
                shader = RenderSystem.getShader();
                if (shader == null || !bindings.extendedShader.isInstance(shader)
                    || shader.getVertexFormat() != bindings.format) {
                    throw new IllegalStateException("No Oculus extended entity shader in current pass");
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
                close();
                throw ex;
            }
        }

        boolean draw(List<Group> groups, int count, int light, int overlay, Matrix4fc pose, Consumer<BufferBuilder> emit) {
            if (!active) return false;
            try {
                var key = new Key(groups, light, overlay, entity, blockEntity, item);
                Entry entry = CACHE.get(key);
                if (entry == null) {
                    long cost = (long) count * 4 * bindings.format.getVertexSize();
                    // Let one larger mesh upload in an otherwise unused frame.
                    if (frameUploadBytes != 0 && frameUploadBytes + cost > FRAME_UPLOAD_BYTES) return false;
                    if (cost > MAX_BYTES) return false;
                    misses++;
                    entry = upload(key, cost, emit);
                } else {
                    hits++;
                }
                MODEL_VIEW.set(RenderSystem.getModelViewMatrix()).mul(pose);
                entry.buffer().bind();
                entry.buffer().drawWithShader(MODEL_VIEW, RenderSystem.getProjectionMatrix(), shader);
                if (shadow) shadowDraws++; else mainDraws++;
                quads += count;
                return true;
            } catch (RuntimeException | LinkageError ex) {
                fail(ex);
                return false;
            }
        }

        @Override
        public void close() {
            try {
                VertexBuffer.unbind();
                BufferUploader.reset();
                type.clearRenderState();
            } finally {
                RenderSystem.setShader(() -> previousShader);
                GlStateManager._glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, drawFramebuffer);
                GlStateManager._glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, readFramebuffer);
                try {
                    bindings.setPhase.invoke(currentPipeline, previousPhase);
                } catch (ReflectiveOperationException ex) {
                    fail(ex);
                }
            }
        }
    }

    private static Entry upload(Key key, long cost, Consumer<BufferBuilder> emit) {
        if (builder == null) builder = new BufferBuilder(262144);
        builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
        try {
            emit.accept(builder);
        } catch (RuntimeException | LinkageError ex) {
            builder.discard();
            throw ex;
        }
        var rendered = builder.end();
        if (rendered.drawState().format() != bindings.format) {
            rendered.release();
            throw new IllegalStateException("Oculus did not extend the vertex buffer");
        }

        while (!CACHE.isEmpty() && (bytes + cost > MAX_BYTES || CACHE.size() >= MAX_ENTRIES)) {
            var oldest = CACHE.entrySet().iterator();
            Entry evicted = oldest.next().getValue();
            oldest.remove();
            bytes -= evicted.bytes();
            evicted.buffer().close();
        }
        var vertexBuffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
        try {
            BufferUploader.reset();
            vertexBuffer.bind();
            vertexBuffer.upload(rendered);
            var entry = new Entry(vertexBuffer, cost);
            CACHE.put(key, entry);
            uploads++;
            bytes += cost;
            frameUploadBytes += cost;
            return entry;
        } catch (RuntimeException | LinkageError ex) {
            vertexBuffer.close();
            throw ex;
        }
    }

    /** Optional dependency. Resolve only on the pinned Forge Oculus/Embeddium stack. */
    private static final class Binding {
        private final Class<?> apiType = type("api.v0.IrisApi");
        private final Class<?> pipelineType = type("pipeline.WorldRenderingPipeline");
        private final Class<?> phaseType = type("pipeline.WorldRenderingPhase");
        private final Class<?> stateType = type("uniforms.CapturedRenderingState");
        private final Class<?> extendedShader = type("pipeline.programs.ExtendedShader");
        private final Object api = apiType.getMethod("getInstance").invoke(null);
        private final Object manager = type("Iris").getMethod("getPipelineManager").invoke(null);
        private final Object state = stateType.getField("INSTANCE").get(null);
        private final Object blockPhase = phaseType.getField("BLOCK_ENTITIES").get(null);
        private final VertexFormat format = (VertexFormat) type("vertices.IrisVertexFormats").getField("ENTITY").get(null);
        private final Method packName = type("Iris").getMethod("getCurrentPackName");
        private final Method packActive = apiType.getMethod("isShaderPackInUse");
        private final Method shadowActive = apiType.getMethod("isRenderingShadowPass");
        private final Method getPipeline = type("pipeline.PipelineManager").getMethod("getPipelineNullable");
        private final Method getPhase = pipelineType.getMethod("getPhase");
        private final Method setPhase = pipelineType.getMethod("setPhase", phaseType);
        private final Method entity = stateType.getMethod("getCurrentRenderedEntity");
        private final Method blockEntity = stateType.getMethod("getCurrentRenderedBlockEntity");
        private final Method item = stateType.getMethod("getCurrentRenderedItem");

        Binding() throws ReflectiveOperationException {}

        Object pipeline() throws ReflectiveOperationException {
            return getPipeline.invoke(manager);
        }

        private static Class<?> type(String name) throws ClassNotFoundException {
            return Class.forName(IRIS + name);
        }
    }
}
