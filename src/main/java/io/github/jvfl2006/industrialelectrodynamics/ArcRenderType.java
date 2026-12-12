package io.github.jvfl2006.industrialelectrodynamics;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;
/** Dedicated depth-tested volume passes. No weather target, no line shader,
 * no manual framebuffer binding. Both use the native view/projection pair. */
final class ArcRenderType extends RenderType {
 private ArcRenderType(){super("ied_arc_unused",DefaultVertexFormat.POSITION_COLOR,VertexFormat.Mode.QUADS,256,false,false,()->{},()->{});}
 static final RenderType GLOW=create("ied_arc_glow",DefaultVertexFormat.POSITION_COLOR,VertexFormat.Mode.QUADS,65536,false,false,
  CompositeState.builder().setShaderState(POSITION_COLOR_SHADER)
   .setTransparencyState(LIGHTNING_TRANSPARENCY).setCullState(CULL)
   .setDepthTestState(LEQUAL_DEPTH_TEST).setWriteMaskState(COLOR_WRITE)
   .setOutputState(MAIN_TARGET).createCompositeState(false));
 static final RenderType SURFACE=create("ied_arc_surface",DefaultVertexFormat.POSITION_COLOR,VertexFormat.Mode.QUADS,65536,false,false,
  CompositeState.builder().setShaderState(POSITION_COLOR_SHADER)
   .setTransparencyState(LIGHTNING_TRANSPARENCY).setCullState(CULL)
   .setDepthTestState(LEQUAL_DEPTH_TEST).setWriteMaskState(COLOR_WRITE)
   .setOutputState(MAIN_TARGET).createCompositeState(false));
 static final RenderType CORE=create("ied_arc_core",DefaultVertexFormat.POSITION_COLOR,VertexFormat.Mode.QUADS,65536,false,false,
  CompositeState.builder().setShaderState(POSITION_COLOR_SHADER)
   .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setCullState(CULL)
   .setDepthTestState(LEQUAL_DEPTH_TEST).setWriteMaskState(COLOR_WRITE)
   .setOutputState(MAIN_TARGET).createCompositeState(false));
}
