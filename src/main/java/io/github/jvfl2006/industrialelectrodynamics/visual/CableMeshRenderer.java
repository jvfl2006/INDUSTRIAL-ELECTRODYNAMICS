/*
 * Copyright 2025 patryk3211
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
// Port of the mesh emission routines from pinned PowerGrid v0.6.2.
// Kept identical to preserve winding, UVs, normals, and model appearance.
package io.github.jvfl2006.industrialelectrodynamics.visual;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;

public final class CableMeshRenderer {
    private CableMeshRenderer(){}
    public static void renderSegment(PoseStack ms, VertexConsumer buffer,
                                     double x1, double y1, double z1, double x2, double y2, double z2,
                                     Vec3 cross1, Vec3 cross2, int light, int color,
                                     float thickness, float thicknessOffset, float uvLength, float lengthOffset, boolean simpleModel) {
        if(simpleModel) {
            quad(ms.last(), buffer, light, color,
                    x1 + cross1.x, y1 + cross1.y, z1 + cross1.z,
                    x1 - cross1.x, y1 - cross1.y, z1 - cross1.z,
                    x2 + cross1.x, y2 + cross1.y, z2 + cross1.z,
                    x2 - cross1.x, y2 - cross1.y, z2 - cross1.z,
                    thickness, thicknessOffset, uvLength, lengthOffset);
            quad(ms.last(), buffer, light, color,
                    x1 + cross2.x, y1 + cross2.y, z1 + cross2.z,
                    x1 - cross2.x, y1 - cross2.y, z1 - cross2.z,
                    x2 + cross2.x, y2 + cross2.y, z2 + cross2.z,
                    x2 - cross2.x, y2 - cross2.y, z2 - cross2.z,
                    thickness, thicknessOffset, uvLength, lengthOffset);
        } else {
            quad(ms.last(), buffer, light, color,
                    x1 + cross1.x, y1 + cross1.y, z1 + cross1.z,
                    x1 - cross2.x, y1 - cross2.y, z1 - cross2.z,
                    x2 + cross1.x, y2 + cross1.y, z2 + cross1.z,
                    x2 - cross2.x, y2 - cross2.y, z2 - cross2.z,
                    cross1.x - cross2.x, cross1.y - cross2.y, cross1.z - cross2.z,
                    thickness, thicknessOffset, uvLength, lengthOffset);
            quad(ms.last(), buffer, light, color,
                    x1 - cross1.x, y1 - cross1.y, z1 - cross1.z,
                    x1 + cross2.x, y1 + cross2.y, z1 + cross2.z,
                    x2 - cross1.x, y2 - cross1.y, z2 - cross1.z,
                    x2 + cross2.x, y2 + cross2.y, z2 + cross2.z,
                    cross2.x - cross1.x, cross2.y - cross1.y, cross2.z - cross1.z,
                    thickness, thicknessOffset, uvLength, lengthOffset);
            quad(ms.last(), buffer, light, color,
                    x1 + cross2.x, y1 + cross2.y, z1 + cross2.z,
                    x1 + cross1.x, y1 + cross1.y, z1 + cross1.z,
                    x2 + cross2.x, y2 + cross2.y, z2 + cross2.z,
                    x2 + cross1.x, y2 + cross1.y, z2 + cross1.z,
                    cross1.x + cross2.x, cross1.y + cross2.y, cross1.z + cross2.z,
                    thickness, thicknessOffset, uvLength, lengthOffset);
            quad(ms.last(), buffer, light, color,
                    x1 - cross2.x, y1 - cross2.y, z1 - cross2.z,
                    x1 - cross1.x, y1 - cross1.y, z1 - cross1.z,
                    x2 - cross2.x, y2 - cross2.y, z2 - cross2.z,
                    x2 - cross1.x, y2 - cross1.y, z2 - cross1.z,
                    -cross1.x - cross2.x, -cross1.y - cross2.y, -cross1.z - cross2.z,
                    thickness, thicknessOffset, uvLength, lengthOffset);
            quad(ms.last(), buffer, light, color,
                    x1 + cross1.x, y1 + cross1.y, z1 + cross1.z,
                    x1 + cross2.x, y1 + cross2.y, z1 + cross2.z,
                    x1 - cross2.x, y1 - cross2.y, z1 - cross2.z,
                    x1 - cross1.x, y1 - cross1.y, z1 - cross1.z,
                    x1 - x2, y1 - y2, z1 - z2,
                    thickness, thicknessOffset, thickness, thicknessOffset);
            quad(ms.last(), buffer, light, color,
                    x2 + cross1.x, y2 + cross1.y, z2 + cross1.z,
                    x2 - cross2.x, y2 - cross2.y, z2 - cross2.z,
                    x2 + cross2.x, y2 + cross2.y, z2 + cross2.z,
                    x2 - cross1.x, y2 - cross1.y, z2 - cross1.z,
                    x2 - x1, y2 - y1, z2 - z1,
                    thickness, thicknessOffset, thickness, thicknessOffset);
        }
    }

    public static void quad(PoseStack.Pose matrix, VertexConsumer buffer, int light, int color,
                            double x1, double y1, double z1, double x2, double y2, double z2,
                            double x3, double y3, double z3, double x4, double y4, double z4,
                            float vLen, float v0, float uLen, float u0) {
        buffer.vertex(matrix.pose(), (float) x1, (float) y1, (float) z1)
                .color(color)
                .uv(u0, v0)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(light)
                .normal(matrix.normal(), 0, 1, 0)
                .endVertex();
        buffer.vertex(matrix.pose(), (float) x2, (float) y2, (float) z2)
                .color(color)
                .uv(u0, v0 + vLen)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(light)
                .normal(matrix.normal(), 0, 1, 0)
                .endVertex();
        buffer.vertex(matrix.pose(), (float) x4, (float) y4, (float) z4)
                .color(color)
                .uv(u0 + uLen, v0 + vLen)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(light)
                .normal(matrix.normal(), 0, 1, 0)
                .endVertex();
        buffer.vertex(matrix.pose(), (float) x3, (float) y3, (float) z3)
                .color(color)
                .uv(u0 + uLen, v0)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(light)
                .normal(matrix.normal(), 0, 1, 0)
                .endVertex();
    }

    public static void quad(PoseStack.Pose matrix, VertexConsumer buffer, int light, int color,
                            double x1, double y1, double z1, double x2, double y2, double z2,
                            double x3, double y3, double z3, double x4, double y4, double z4,
                            double nX, double nY, double nZ,
                            float vLen, float v0, float uLen, float u0) {
        var nLen = Math.sqrt(nX * nX + nY * nY + nZ * nZ);
        nX /= nLen; nY /= nLen; nZ /= nLen;
        buffer.vertex(matrix.pose(), (float) x1, (float) y1, (float) z1)
                .color(color)
                .uv(u0, v0)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(light)
                .normal(matrix.normal(), (float) nX, (float) nY, (float) nZ)
                .endVertex();
        buffer.vertex(matrix.pose(), (float) x2, (float) y2, (float) z2)
                .color(color)
                .uv(u0, v0 + vLen)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(light)
                .normal(matrix.normal(), (float) nX, (float) nY, (float) nZ)
                .endVertex();
        buffer.vertex(matrix.pose(), (float) x4, (float) y4, (float) z4)
                .color(color)
                .uv(u0 + uLen, v0 + vLen)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(light)
                .normal(matrix.normal(), (float) nX, (float) nY, (float) nZ)
                .endVertex();
        buffer.vertex(matrix.pose(), (float) x3, (float) y3, (float) z3)
                .color(color)
                .uv(u0 + uLen, v0)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(light)
                .normal(matrix.normal(), (float) nX, (float) nY, (float) nZ)
                .endVertex();
    }

    public static void quad(PoseStack.Pose matrix, VertexConsumer buffer, int color,
                            double x1, double y1, double z1, double x2, double y2, double z2,
                            double x3, double y3, double z3, double x4, double y4, double z4) {
        buffer.vertex(matrix.pose(), (float) x1, (float) y1, (float) z1)
                .color(color)
                .endVertex();
        buffer.vertex(matrix.pose(), (float) x2, (float) y2, (float) z2)
                .color(color)
                .endVertex();
        buffer.vertex(matrix.pose(), (float) x4, (float) y4, (float) z4)
                .color(color)
                .endVertex();
        buffer.vertex(matrix.pose(), (float) x3, (float) y3, (float) z3)
                .color(color)
                .endVertex();
    }
}
