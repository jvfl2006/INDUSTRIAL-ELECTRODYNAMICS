package io.github.jvfl2006.industrialelectrodynamics;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;
/** Own position/color quad pass. No weather target, no line shader, no
 * texture or lighting dependency, and no manual framebuffer binding. */
final class ArcRenderType extends RenderType {
 private ArcRenderType(){super("ied_arc_unused",DefaultVertexFormat.POSITION_COLOR,VertexFormat.Mode.QUADS,256,false,false,()->{},()->{});}
 static final RenderType CHANNEL=create("ied_arc_channel",DefaultVertexFormat.POSITION_COLOR,VertexFormat.Mode.QUADS,65536,false,false,
  CompositeState.builder().setShaderState(POSITION_COLOR_SHADER)
   .setTransparencyState(LIGHTNING_TRANSPARENCY).setCullState(NO_CULL)
   .setDepthTestState(LEQUAL_DEPTH_TEST).setWriteMaskState(COLOR_WRITE)
   .setOutputState(MAIN_TARGET).createCompositeState(false));
}
