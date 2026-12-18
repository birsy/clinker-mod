#version 430
#veil:buffer veil:camera Camera
#include clinker:cloud_layer

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 TexCoord;

uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform vec4 SkyColor;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

uniform int CellSize;
uniform int ChunkCount;
uniform int ChunkSize;
uniform vec2 CameraChunkOffset;
uniform ivec2 CameraChunkPos;

out vec2 texCoord;
out vec4 vertexColor;
out vec2 cellPos;
flat out ivec2 cellOffset;

void main() {
    ivec2 cameraChunkCell = CameraChunkPos * ChunkCount;
    ivec2 cameraCell = cameraChunkCell + ivec2(int(CameraChunkOffset.x / CellSize), int(CameraChunkOffset.y / CellSize));
    vec2 cameraCellOffset = CameraChunkOffset - floor(CameraChunkOffset / CellSize) * CellSize;

    vec3 cPos = Position + vec3(0.5, 0.0, 0.5) * ChunkCount;
    ivec2 worldCell = ivec2(int(cPos.x), int(cPos.z)) + cameraChunkCell;

    float brightness, alpha, baseOffset, displacement;
    sampleCloud(worldCell, vec2(0.0).xy, cameraCell, cameraCellOffset, CellSize, FogEnd, 1.0, brightness, alpha, baseOffset, displacement);

    vec3 pos = cPos * CellSize + vec3(0.0, -(displacement + baseOffset * 2.0), 0.0);

    vec4 localPos = ModelViewMat * vec4(pos, 1.0);
    gl_Position = ProjMat * localPos;

    float distanceFade = smoothstep(CellSize, CellSize * 3.0, length(localPos.xyz));

    texCoord = TexCoord;
    vertexColor = vec4(vec3(brightness), alpha * distanceFade);
    cellPos = cPos.xz;
    cellOffset = cameraChunkCell;
}