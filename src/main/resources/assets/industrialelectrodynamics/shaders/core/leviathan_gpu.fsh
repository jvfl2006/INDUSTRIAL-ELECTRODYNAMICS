#version 150
#moj_import <fog.glsl>

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;

in float distanceToCamera;
in vec4 litVertex;
in vec4 worldLight;
in vec4 damageOverlay;
in vec2 atlasUV;
out vec4 fragColor;

void main() {
    vec4 surface = texture(Sampler0, atlasUV);
    if (surface.a < 0.1) discard;
    surface *= litVertex * ColorModulator;
    surface.rgb = mix(damageOverlay.rgb, surface.rgb, damageOverlay.a);
    fragColor = linear_fog(surface * worldLight, distanceToCamera, FogStart, FogEnd, FogColor);
}
