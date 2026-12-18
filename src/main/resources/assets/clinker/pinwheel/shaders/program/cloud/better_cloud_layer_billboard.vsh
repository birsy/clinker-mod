#version 430
#veil:buffer veil:camera Camera
#include clinker:cloud_layer

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 TexCoord;

layout(std430) buffer CloudChunkData {
    int packedChunkPositions[];
};

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform vec4 SkyColor;

uniform int CellSize;
uniform int ChunkCount;
uniform int ChunkSize;
uniform vec2 CameraChunkOffset;
uniform ivec2 CameraChunkPos;
uniform int LOD;
uniform float LodStartRadius;
uniform float LodEndRadius;
uniform float LodMinRadius;
uniform float LodMaxRadius;

out vec2 texCoord;
out vec4 vertexColor;
out vec2 billboardRadius;
out float distance;
out float centerDistance;
out vec4 billboardRandom;

float map(float value, float min1, float max1, float min2, float max2) {
    return clamp(min2 + (value - min1) * (max2 - min2) / (max1 - min1), min2, max2);
}

vec4 hash42(vec2 p) {
    vec4 p4 = fract(vec4(p.xyxy) * vec4(.1031, .1030, .0973, .1099));
    p4 += dot(p4, p4.wzxy+33.33);
    return fract((p4.xxyz+p4.yzzw)*p4.zywx);
}

void main() {
    int packedChunkPos = packedChunkPositions[gl_InstanceID];
    ivec2 chunkPos = ivec2(packedChunkPos >> 16, (packedChunkPos << 16) >> 16);

    ivec2 cameraCell = CameraChunkPos * ChunkCount + ivec2(int(CameraChunkOffset.x / CellSize), int(CameraChunkOffset.y / CellSize));
    vec2 cameraCellOffset = CameraChunkOffset - floor(CameraChunkOffset / CellSize) * CellSize;

    ivec2 worldChunk = chunkPos + CameraChunkPos;
    ivec2 worldCell = worldChunk * ChunkCount + ivec2(int(Position.x), int(Position.z));
    vec4 randoms = hash42(vec2(worldCell % 128));

    vec3 chunkOffset = vec3(chunkPos.x * ChunkSize, 0.0, chunkPos.y * ChunkSize);
    vec3 chunkSpaceCenter = (Position + vec3(randoms.x, 0.0, randoms.y)) * CellSize;
    vec3 randomOffset = (vec3(randoms.x, 0.0, randoms.y) * 2.0 - 1.0) * CellSize;
    vec3 cameraSpaceCenter = chunkOffset + chunkSpaceCenter + randomOffset;

    float brightness, alpha, baseOffset, displacement;
    sampleCloud(worldCell, randomOffset.xz, cameraCell, cameraCellOffset, CellSize, FogEnd, 1.0, brightness, alpha, baseOffset, displacement);

    float horizontalDist = length(cameraSpaceCenter.xz - CameraChunkOffset);
    float factor = horizontalDist / LodMaxRadius;
    float lodScale = clamp(factor * 16.0, 1.0, 16.0);

    float lodFade = 1.0 - smoothstep(mix(LodStartRadius, LodEndRadius, 0.4), LodEndRadius, horizontalDist);
    float radius = 1.5 * CellSize * lodScale;
    float squash = 1.0 + (1.0 - abs(dot(normalize(Camera.IViewMat[2].xyz), vec3(0.0,1.0,0.0))));

    cameraSpaceCenter += vec3(0.0, -displacement, 0.0);

    vec3 billboardOffset = (TexCoord.x * normalize(Camera.IViewMat[0].xyz) * squash + TexCoord.y * normalize(Camera.IViewMat[1].xyz)) * radius;
    vec3 vertexPos = cameraSpaceCenter + billboardOffset;
    vec4 viewPos = ModelViewMat * vec4(vertexPos, 1.0);
    gl_Position = ProjMat * viewPos;

    vec3 cloudColor = cloudColor(SkyColor.rgb, FogColor.rgb, brightness);
    float cloudAlpha = alpha * smoothstep(0.0, radius, -viewPos.z) * lodFade;

#ifdef SKIP_ALPHA
    // cull in da inner pass
    if (cloudAlpha < 0.98) gl_Position = vec4(0.0 / 0.0);
#endif

    texCoord = TexCoord;
    vertexColor = vec4(cloudColor, cloudAlpha);
    billboardRadius = vec2(radius * squash, radius);
    distance = length(viewPos.xyz);
    centerDistance = -viewPos.z;
    billboardRandom = randoms;
}