#version 150
#moj_import <light.glsl>
#moj_import <fog.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

uniform sampler2D Sampler1;
uniform sampler2D Sampler2;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform mat3 IViewRotMat;
uniform mat4 LeviathanPose;
uniform mat3 LeviathanNormal;
uniform vec2 LeviathanLight;
uniform vec2 LeviathanOverlay;
uniform int FogShape;
uniform vec3 Light0_Direction;
uniform vec3 Light1_Direction;

out float distanceToCamera;
out vec4 litVertex;
out vec4 worldLight;
out vec4 damageOverlay;
out vec2 atlasUV;

void main() {
    // Perform the original rigid-pose transforms on the GPU, including normals.
    vec4 posed = LeviathanPose * vec4(Position, 1.0);
    vec3 n = LeviathanNormal * Normal;
    gl_Position = ProjMat * ModelViewMat * posed;
    distanceToCamera = fog_distance(ModelViewMat, IViewRotMat * posed.xyz, FogShape);
    litVertex = minecraft_mix_light(Light0_Direction, Light1_Direction, n, Color);
    worldLight = texelFetch(Sampler2, ivec2(LeviathanLight) / 16, 0);
    damageOverlay = texelFetch(Sampler1, ivec2(LeviathanOverlay), 0);
    atlasUV = UV0;
}
