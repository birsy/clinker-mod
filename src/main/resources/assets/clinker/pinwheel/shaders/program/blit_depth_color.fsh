uniform sampler2D DiffuseSampler;
uniform sampler2D DiffuseDepthSampler;

in vec2 texCoord;

out vec4 fragColor;

void main() {
    gl_FragDepth = texture(DiffuseDepthSampler, texCoord).r;
    fragColor = texture(DiffuseSampler, texCoord);
}