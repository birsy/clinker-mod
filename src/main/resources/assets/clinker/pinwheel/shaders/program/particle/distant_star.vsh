#version 430
#include veil:fog

in vec3 Position;
in vec2 UV0;
in vec4 Color;
in ivec2 UV2;

uniform sampler2D StarColorSampler;

uniform float GameTime;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform int FogShape;

out float vertexDistance;
out vec2 texCoord;
out vec4 vertexColor;
out float fanciness;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vertexDistance = fog_distance(Position, FogShape);
    texCoord = UV0;
    vertexColor = texture(StarColorSampler, vec2(Color.g, Color.g) * 30.0) * Color.a;
    fanciness = step(0.5, Color.r);

    // twinkle animation
    float twinkle = GameTime * 1000.0 * ((Color.b * 2.0) - 1.0);
    vec2 rUV = UV0 * 2.0 - 1.0;
    // scale
    rUV /= mix(mix(Color.b, 1.0, sin(twinkle * 0.9 + fract(Color.r * 2.0) * 100.0) * 2.0 - 1.0), 1.0, 0.9);
    // rotate
    float angle = sin(twinkle * 2.0);
    float cosA = cos(angle), sinA = sin(angle);
    mat2 rotationMat = mat2(
        cosA, sinA,
        -sinA, cosA
    );
    rUV = rotationMat * rUV;
    rUV = rUV * 0.5 + 0.5;

    texCoord = rUV;

}