#version 430
#include clinker:dither
#include clinker:cloud_layer

uniform vec4 FogColor;
uniform vec4 SkyColor;

in vec2 texCoord;
in vec4 vertexColor;
in vec2 cellPos;
flat in ivec2 cellOffset;

out vec4 fragColor;

void main() {
    vec4 col = vertexColor;
    int x = int(gl_FragCoord.x), y = int(gl_FragCoord.y);
    col.a = dither(x, y, col.a);

    float brightness = col.r;
    int scale = 256;
    vec2 uv = (cellOffset + (floor(cellPos * 1.0) / 1.0)) / float(scale);
    vec4 text = texture(CloudDensitySampler, uv);

    brightness += 0.1 * (text.a * 2.0 - 1.0) * (1.0 - (abs(brightness - 0.5) * 2.0));
    brightness = smoothstep(0.0, 1.0, brightness);

    col.rgb = cloudColor(SkyColor.rgb, FogColor.rgb, brightness).rgb;

    col.rgb = vec3(
        actuallyDither(x, y, col.r),
        actuallyDither(x, y, col.g),
        actuallyDither(x, y, col.b)
    );
    if (col.a < 0.01) discard;
    fragColor = col;
}



















































































































































