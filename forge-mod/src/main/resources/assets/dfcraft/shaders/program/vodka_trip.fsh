#version 150

uniform sampler2D DiffuseSampler;
uniform float Intensity;
uniform float Time;
in vec2 texCoord;
out vec4 fragColor;

void main() {
    float amt = clamp(Intensity, 0.0, 1.0);
    vec2 wave = vec2(
        sin(texCoord.y * 18.0 + Time * 3.5) * 0.008,
        cos(texCoord.x * 14.0 + Time * 2.7) * 0.006
    ) * amt;

    vec2 split = vec2(0.009 * amt * (0.6 + 0.4 * sin(Time * 4.0)), 0.0);
    float r = texture(DiffuseSampler, clamp(texCoord + wave + split, 0.001, 0.999)).r;
    float g = texture(DiffuseSampler, clamp(texCoord + wave, 0.001, 0.999)).g;
    float b = texture(DiffuseSampler, clamp(texCoord + wave - split, 0.001, 0.999)).b;
    vec3 col = vec3(r, g, b);

    vec2 centered = texCoord - vec2(0.5);
    float dist = length(centered);
    vec3 neon = vec3(
        0.5 + 0.5 * sin(Time * 2.2 + dist * 6.0),
        0.3 + 0.4 * cos(Time * 1.9 + texCoord.x * 4.0),
        0.7 + 0.3 * sin(Time * 2.8 + texCoord.y * 5.0)
    );
    float vig = smoothstep(0.25, 0.78, dist) * 0.42 * amt;
    fragColor = vec4(mix(col, col * 0.75 + neon * 0.45, vig), 1.0);
}
