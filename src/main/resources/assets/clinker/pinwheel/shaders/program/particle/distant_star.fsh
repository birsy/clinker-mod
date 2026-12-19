#version 430
#include veil:space_helper
#include veil:fog

uniform vec2 ScreenResolution;

uniform sampler2D StarTextureSampler;
uniform sampler2D DiffuseDepthSampler;

uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;

in float vertexDistance;
in vec2 texCoord;
in vec4 vertexColor;
in float fanciness;

out vec4 fragColor;

void main() {
    vec2 screenCoords = gl_FragCoord.xy / ScreenResolution;
	float sceneDistance = texelFetch(DiffuseDepthSampler, ivec2(gl_FragCoord.xy), 0).r;
	sceneDistance = length(screenToViewSpace(screenCoords, sceneDistance).xyz);
	float geometryDistance = length(screenToViewSpace(screenCoords, gl_FragCoord.z).xyz);
	float distanceThroughGeometry = sceneDistance - geometryDistance;
	float geoProximityFade = smoothstep(0.0, 15.0, distanceThroughGeometry);
    geoProximityFade *= smoothstep(24.0, 48.0, geometryDistance);

    vec4 starTexture = texture(StarTextureSampler, texCoord);
    float starAlpha = mix(starTexture.r, starTexture.g, fanciness) + starTexture.b * vertexColor.a * 0.5;

    vec4 starColor = linear_fog(vertexColor * starAlpha * geoProximityFade, vertexDistance, FogStart, FogEnd, vec4(0.0));

    if (starColor.a < 0.001) discard;
    fragColor = starColor;
}


